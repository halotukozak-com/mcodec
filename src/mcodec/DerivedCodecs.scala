package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import halotukozak.made.NotExists
import halotukozak.commons.raise.*

private val Absent: AnyRef = new AnyRef

/**
 * Open-addressed `String -> Int` field lookup: no boxing, no `Option`, immutable once built.
 * Replaces `labels.zipWithIndex.toMap` on the read hot path.
 */
private final class FieldLookup(names: Array[String]):
  private val mask =
    var c = 8
    while c < names.length * 2 do c <<= 1
    c - 1
  // 0 = empty; else (field index + 1). Filled once here, never written afterwards.
  private val slots: Array[Int]^{} =
    val built = new Array[Int](mask + 1)
    var i = 0
    while i < names.length do
      var s = names(i).hashCode & mask
      while built(s) != 0 do s = (s + 1) & mask
      built(s) = i + 1
      i += 1
    caps.freeze(built)

  /** Field index for `name`, or -1 if it is not a known field. */
  def indexOf(name: String): Int =
    var s = name.hashCode & mask
    var e = slots(s)
    while e != 0 do
      if names(e - 1) == name then return e - 1
      s = (s + 1) & mask
      e = slots(s)
    -1

final class ProductCodec[T](
  typeName: String,
  labels: Array[String]^{},
  childCodecsByName: -> Array[MCodec[Any]]^{},
  defaults: Array[Any | NotExists],
  optionalFlags: Array[Boolean],
  branches: Array[AnyBranch | Null],
  transientDefaultFlags: Array[Boolean],
  outOfOrderFlags: Array[Boolean],
  fromArray: Array[Any] => T,
  genLabels: Array[String],
  genGetters: Array[T -> Any],
  genCodecsByName: -> Array[MCodec[Any]]^{},
) extends ObjectCodec[T],
    SizedCodec[T]:
  private[mcodec] def bodyFieldNames: Array[String]^{} = labels
  private lazy val childCodecs = childCodecsByName
  private lazy val genCodecs = genCodecsByName
  private val fields: FieldLookup^{} = new FieldLookup(labels)

  // Only an `@optionalParam` field is optional: omitted when empty, and empty when missing. Without the annotation
  // `None` and `null` are written like any other value.
  private val empties: Array[AnyBranch | Null]^{} =
    caps.freeze(Array.tabulate(labels.length)(i => if optionalFlags(i) then branches(i) else null))

  // Single source of truth for both counting and writing. Structural `==` is the
  // transient-default contract; Array-typed defaults compare by reference (rarely omitted).
  private def isEmpty(i: Int, value: Any): Boolean = empties(i) match
    case null => false
    case empty => empty.isFailed(value)

  private def isOmitted(i: Int, p: Product): Boolean =
    isEmpty(i, p.productElement(i)) ||
      (transientDefaultFlags(i) && defaults(i) != null && defaults(i) == p.productElement(i))

  private[mcodec] def writtenFieldCount(value: T): Int =
    val p = value.asInstanceOf[Product]
    var omitted = 0
    var i = 0
    while i < labels.length do
      if isOmitted(i, p) then omitted += 1
      i += 1
    (labels.length - omitted) + genLabels.length

  def sizeOf(value: T): Int = writtenFieldCount(value)

  private[mcodec] def writeFieldsOnly(out: ObjectOutput^, value: T)(using Raise[WriteFailure]): Unit =
    val p = value.asInstanceOf[Product]
    var i = 0
    while i < labels.length do
      val v = p.productElement(i)
      if isOmitted(i, p) then ()
      else
        val codec = childCodecs(i)
        out.writeField(labels(i))(codec.write(_, v))
      i += 1
    var g = 0
    while g < genLabels.length do
      val codec = genCodecs(g)
      val generated = genGetters(g)(value)
      out.writeField(genLabels(g))(codec.write(_, generated))
      g += 1

  def writeObject(out: ObjectOutput^, value: T)(using Raise[WriteFailure]): Unit =
    if out.wantsDeclaredSize then out.declareSize(writtenFieldCount(value))
    writeFieldsOnly(out, value)

  def readObject(in: ObjectInput^)(using Raise[ReadFailure]): T =
    withError[ReadFailure, ReadFailure, T](_.withRootType(typeName)):
      val n = labels.length
      // `Absent` sentinel marks a still-unfilled slot, so an explicitly-read `null`
      // (a `T | Null` field) is distinguishable from a missing field without a second array.
      val values = Array.fill[Any](n)(Absent)
      val deferred = scala.collection.mutable.ArrayBuffer.empty[(Int, CapturedValue)]
      while in.hasNext do
        in.withField[Unit]: f =>
          val idx = fields.indexOf(f.fieldName)
          if idx < 0 then f.skip()
          else if outOfOrderFlags(idx) then deferred += (idx -> CapturedValue.capture(f))
          else
            values(idx) = withField(f.fieldName):
              childCodecs(idx).read(f)
      deferred.foreach: (idx, cv) =>
        values(idx) = withField(labels(idx)):
          childCodecs(idx).read(new CapturedInput(cv))
      var i = 0
      while i < n do
        if values(i).asInstanceOf[AnyRef] eq Absent then
          values(i) = defaults(i) match
            case NotExists =>
              empties(i) match
                case null => raise(new MissingField(s"missing field: ${labels(i)}"))
                case empty => empty.empty[Any]
            case d => d
        i += 1
      fromArray(values)

final class NestedSumCodec[T](
  typeName: String,
  caseNames: Array[String]^{},
  caseCodecs: -> Array[MCodec[Any]]^{},
  ordinalOf: T => Int,
  defaultCaseIdx: Int,
) extends ObjectCodec[T],
    SizedCodec[T]:
  // ADT-04 flat-mode reuse hook: nested mode is structurally collision-free
  // (discriminator is the wrapper key), so this is vacuous now but guards flat sum mode.
  if caseNames.distinct.length != caseNames.length then
    throw ReadFailure(s"$typeName: duplicate case discriminator names: ${caseNames.mkString(", ")}")
  private lazy val codecs = caseCodecs
  def sizeOf(value: T): Int = 1
  def writeObject(out: ObjectOutput^, value: T)(using Raise[WriteFailure]): Unit =
    val idx = ordinalOf(value)
    if out.wantsDeclaredSize then out.declareSize(1)
    out.writeField(caseNames(idx))(codecs(idx).write(_, value))
  def readObject(in: ObjectInput^)(using Raise[ReadFailure]): T =
    withError[ReadFailure, ReadFailure, T](_.withRootType(typeName)):
      if !in.hasNext then
        if defaultCaseIdx >= 0 then defaultRead()
        else raise(new MissingCase(s"$typeName: expected single-field case wrapper, got empty object"))
      else
        val result = in.withField[T]: f =>
          val idx = caseNames.indexOf(f.fieldName)
          if idx < 0 then
            if defaultCaseIdx >= 0 then
              f.skip()
              defaultRead()
            else raise(new UnknownCase(s"unknown case ${f.fieldName}"))
          else
            withCase(f.fieldName):
              codecs(idx).read(f)
            .asInstanceOf[T]
        if in.hasNext then raise(new NotSingleField(s"$typeName: expected single-field case wrapper, got extra fields"))
        result

  private def defaultRead()(using Raise[ReadFailure]): T = codecs(defaultCaseIdx) match
    case s: SingletonCodec[?] => s.value.asInstanceOf[T]
    case _ =>
      raise(ReadFailure(s"$typeName: @defaultCase fallback on absent/unknown discriminator requires a singleton case"))

final class FlatSumCodec[T](
  typeName: String,
  caseNames: Array[String]^{},
  caseCodecs: -> Array[MCodec[Any]]^{},
  ordinalOf: T => Int,
  caseFieldName: String,
  defaultCaseIdx: Int,
) extends ObjectCodec[T],
    SizedCodec[T]:
  if caseNames.distinct.length != caseNames.length then
    throw ReadFailure(s"$typeName: duplicate case discriminator names: ${caseNames.mkString(", ")}")
  private lazy val codecs = caseCodecs
  // ADT-04 LIVE: the flat discriminator key must not collide with any case body field name.
  private lazy val guardChecked =
    var i = 0
    while i < codecs.length do
      val fields = bodyFieldNames(codecs(i))
      if fields.contains(caseFieldName) then
        throw ReadFailure(
          s"$typeName: flat discriminator key '$caseFieldName' collides with field of case ${caseNames(i)}",
        )
      i += 1
    true

  private def bodyFieldNames(codec: MCodec[Any]): Array[String]^{} = codec match
    case p: ProductCodec[?] => p.bodyFieldNames
    case s: SingletonCodec[?] => s.bodyFieldNames
    case _ => caps.freeze(Array.empty[String])

  private def bodySize(value: T): Int =
    ordinalOf(value) match
      case idx =>
        codecs(idx) match
          case p: ProductCodec[Any @unchecked] => p.writtenFieldCount(value)
          case s: SizedCodec[Any @unchecked] => s.sizeOf(value)
          case _ => 0

  def sizeOf(value: T): Int = 1 + bodySize(value)

  def writeObject(out: ObjectOutput^, value: T)(using Raise[WriteFailure]): Unit =
    val idx = ordinalOf(value)
    val _ = guardChecked
    if out.wantsDeclaredSize then out.declareSize(1 + bodySize(value))
    out.writeField(caseFieldName)(_.writeSimple().writeString(caseNames(idx)))
    codecs(idx) match
      case p: ProductCodec[Any @unchecked] => p.writeFieldsOnly(out, value)
      case _: SingletonCodec[Any @unchecked] => ()
      case other => other.asInstanceOf[ObjectCodec[Any]].writeObject(out, value)

  def readObject(in: ObjectInput^)(using Raise[ReadFailure]): T =
    withError[ReadFailure, ReadFailure, T](_.withRootType(typeName)):
      val _ = guardChecked
      val buf = Vector.newBuilder[(String, CapturedValue)]
      var caseName: String | Null = null
      while in.hasNext do
        in.withField[Unit]: f =>
          if f.fieldName == caseFieldName then caseName = f.readSimple().readString()
          else buf += (f.fieldName -> CapturedValue.capture(f)): Unit
      val idx = caseName match
        case null => defaultCaseIdx
        case cn =>
          val i = caseNames.indexOf(cn)
          if i < 0 then defaultCaseIdx else i
      if idx < 0 then
        caseName match
          case null => raise(new MissingCase(s"$typeName: missing discriminator field '$caseFieldName'"))
          case cn => raise(new UnknownCase(s"$typeName: unknown case $cn"))
      val replay = new ReplayObjectInput(buf.result())
      withCase(caseNames(idx)):
        codecs(idx).asInstanceOf[ObjectCodec[Any]].readObject(replay).asInstanceOf[T]

final class EnumStringCodec[T](
  typeName: String,
  caseNames: Array[String]^{},
  caseCodecs: -> Array[MCodec[Any]]^{},
  ordinalOf: T => Int,
) extends SimpleCodec[T]:
  private lazy val values: Array[Any]^{} = caps.freeze(caseCodecs.map:
    case s: SingletonCodec[?] => s.value
    case _ => throw ReadFailure(s"$typeName: @stringEnum requires every case to be a singleton"))
  def writeSimple(out: SimpleOutput^, value: T)(using Raise[WriteFailure]): Unit =
    out.writeString(caseNames(ordinalOf(value)))
  def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): T =
    val s = in.readString()
    val idx = caseNames.indexOf(s)
    if idx < 0 then raise(ReadFailure(s"$typeName: unknown case $s"))
    else values(idx).asInstanceOf[T]

final class SingletonCodec[T](val value: T) extends ObjectCodec[T], SizedCodec[T]:
  private[mcodec] def bodyFieldNames: Array[String]^{} = caps.freeze(Array.empty[String])
  def sizeOf(value: T): Int = 0
  def writeObject(out: ObjectOutput^, v: T)(using Raise[WriteFailure]): Unit = ()
  def readObject(in: ObjectInput^)(using Raise[ReadFailure]): T = value

final class TransparentCodec[T, E](wrap: E => T, unwrap: T => E, inner: MCodec[E]) extends MCodec[T]:
  def read(in: Input^)(using Raise[ReadFailure]): T = wrap(inner.read(in))
  def write(out: Output^, v: T)(using Raise[WriteFailure]): Unit = inner.write(out, unwrap(v))
