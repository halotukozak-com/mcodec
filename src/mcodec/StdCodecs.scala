package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import java.util as ju
import scala.collection.Factory
import scala.collection.immutable.HashSet
import scala.reflect.ClassTag
import halotukozak.commons.raise.*

trait StdCodecs extends LowPriorityStdCodecs:
  given intCodec: SimpleCodec[Int]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): Int = in.readInt()
    def writeSimple(out: SimpleOutput^, v: Int)(using Raise[WriteFailure]): Unit = out.writeInt(v)

  given longCodec: SimpleCodec[Long]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): Long = in.readLong()
    def writeSimple(out: SimpleOutput^, v: Long)(using Raise[WriteFailure]): Unit = out.writeLong(v)

  given doubleCodec: SimpleCodec[Double]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): Double = in.readDouble()
    def writeSimple(out: SimpleOutput^, v: Double)(using Raise[WriteFailure]): Unit = out.writeDouble(v)

  given booleanCodec: SimpleCodec[Boolean]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): Boolean = in.readBoolean()
    def writeSimple(out: SimpleOutput^, v: Boolean)(using Raise[WriteFailure]): Unit = out.writeBoolean(v)

  given stringCodec: SimpleCodec[String]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): String = in.readString()
    def writeSimple(out: SimpleOutput^, v: String)(using Raise[WriteFailure]): Unit = out.writeString(v)

  given bigIntCodec: SimpleCodec[BigInt]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): BigInt = in.readBigInt()
    def writeSimple(out: SimpleOutput^, v: BigInt)(using Raise[WriteFailure]): Unit = out.writeBigInt(v)

  given bigDecimalCodec: SimpleCodec[BigDecimal]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): BigDecimal = in.readBigDecimal()
    def writeSimple(out: SimpleOutput^, v: BigDecimal)(using Raise[WriteFailure]): Unit = out.writeBigDecimal(v)

  given uuidCodec: SimpleCodec[ju.UUID]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): ju.UUID =
      try ju.UUID.fromString(in.readString())
      catch case e: IllegalArgumentException => raise(ReadFailure("invalid UUID", e))
    def writeSimple(out: SimpleOutput^, v: ju.UUID)(using Raise[WriteFailure]): Unit = out.writeString(v.toString)

  given byteCodec: SimpleCodec[Byte]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): Byte = in.readByte()
    def writeSimple(out: SimpleOutput^, v: Byte)(using Raise[WriteFailure]): Unit = out.writeByte(v)

  given shortCodec: SimpleCodec[Short]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): Short = in.readShort()
    def writeSimple(out: SimpleOutput^, v: Short)(using Raise[WriteFailure]): Unit = out.writeShort(v)

  given charCodec: SimpleCodec[Char]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): Char = in.readChar()
    def writeSimple(out: SimpleOutput^, v: Char)(using Raise[WriteFailure]): Unit = out.writeChar(v)

  given floatCodec: SimpleCodec[Float]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): Float = in.readFloat()
    def writeSimple(out: SimpleOutput^, v: Float)(using Raise[WriteFailure]): Unit = out.writeFloat(v)

  // epoch millis; java.sql.Timestamp covered as Date subclass
  given dateCodec: SimpleCodec[ju.Date]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): ju.Date = new ju.Date(in.readTimestamp())
    def writeSimple(out: SimpleOutput^, v: ju.Date)(using Raise[WriteFailure]): Unit = out.writeTimestamp(v.getTime)

  given byteArrayCodec: SimpleCodec[Array[Byte]^{}]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): Array[Byte]^{} = in.readBinary()
    def writeSimple(out: SimpleOutput^, v: Array[Byte]^{})(using Raise[WriteFailure]): Unit = out.writeBinary(v)

  given symbolCodec: SimpleCodec[Symbol]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): Symbol = Symbol(in.readString())
    def writeSimple(out: SimpleOutput^, v: Symbol)(using Raise[WriteFailure]): Unit = out.writeString(v.name)

  given unitCodec: MCodec[Unit]:
    def read(in: Input^)(using Raise[ReadFailure]): Unit =
      if in.readNull() then () else raise(ReadFailure("expected null for Unit"))
    def write(out: Output^, v: Unit)(using Raise[WriteFailure]): Unit = out.writeNull()

  given nullCodec: MCodec[Null]:
    def read(in: Input^)(using Raise[ReadFailure]): Null =
      if in.readNull() then null else raise(ReadFailure("expected null"))
    def write(out: Output^, v: Null)(using Raise[WriteFailure]): Unit = out.writeNull()

  given voidCodec: MCodec[Void | Null]:
    def read(in: Input^)(using Raise[ReadFailure]): Void | Null =
      if in.readNull() then null else raise(ReadFailure("expected null for Void"))
    def write(out: Output^, v: Void | Null)(using Raise[WriteFailure]): Unit = out.writeNull()

  given nothingCodec: MCodec[Nothing]:
    def read(in: Input^)(using Raise[ReadFailure]): Nothing = raise(ReadFailure("cannot read a Nothing value"))
    def write(out: Output^, v: Nothing)(using Raise[WriteFailure]): Unit = raise(
      WriteFailure("cannot write a Nothing value"),
    )

  given optionCodec: [T: MCodec] => MCodec[Option[T]]:
    def write(out: Output^, value: Option[T])(using Raise[WriteFailure]): Unit = value match
      case Some(x) => MCodec.write(out, x)
      case None => out.writeNull()
    def read(in: Input^)(using Raise[ReadFailure]): Option[T] =
      if in.readNull() then None else Some(MCodec.read[T](in))

  given eitherCodec: [L: MCodec, R: MCodec] => ObjectCodec[Either[L, R]]:
    def writeObject(out: ObjectOutput^, v: Either[L, R])(using Raise[WriteFailure]): Unit = v match
      case Left(l) => out.writeField("Left")(MCodec.write(_, l))
      case Right(r) => out.writeField("Right")(MCodec.write(_, r))
    def readObject(in: ObjectInput^)(using Raise[ReadFailure]): Either[L, R] =
      if !in.hasNext then raise(ReadFailure("expected Left/Right field, got empty object"))
      in.withField[Either[L, R]]: f =>
        f.fieldName match
          case "Left" => Left(withCase("Left")(MCodec.read[L](f)))
          case "Right" => Right(withCase("Right")(MCodec.read[R](f)))
          case other => raise(ReadFailure(s"expected Left/Right, got field: $other"))

  inline given tupleCodec: [T <: Tuple] => TupleCodec[T] =
    TupleCodec(compiletime.summonAll[Tuple.Map[T, MCodec]].toList.asInstanceOf[List[MCodec[Any]]])

  protected class TupleCodec[T <: Tuple](codecs: List[MCodec[Any]]) extends ListCodec[T]:
    def writeList(out: ListOutput^, value: T)(using Raise[WriteFailure]): Unit =
      if out.wantsDeclaredSize then out.declareSize(codecs.size)
      val it = value.productIterator
      codecs.foreach(c => out.writeElement(c.write(_, it.next())))
    def readList(in: ListInput^)(using Raise[ReadFailure]): T =
      var idx = 0
      val elems = codecs.map: c =>
        if !in.hasNext then raise(ReadFailure("expected tuple element"))
        val at = idx
        idx += 1
        in.withElement(element => withIndex(at)(c.read(element)))
      Tuple.fromArray(elems.toArray[Any]).asInstanceOf[T]

  private class CollectionCodec[C[X] <: Iterable[X], T: MCodec](using fac: Factory[T, C[T]]) extends ListCodec[C[T]]:
    def writeList(out: ListOutput^, value: C[T])(using Raise[WriteFailure]): Unit =
      if out.wantsDeclaredSize then out.declareSize(value.size)
      value.foreach(element => out.writeElement(MCodec.write(_, element)))
    def readList(in: ListInput^)(using Raise[ReadFailure]): C[T] =
      val b = fac.newBuilder
      var idx = 0
      while in.hasNext do
        val at = idx
        b += in.withElement(element => withIndex(at)(MCodec.read[T](element)))
        idx += 1
      b.result()

  given seqCodec: [C[X] <: collection.Seq[X], T: MCodec] => Factory[T, C[T]] => ListCodec[C[T]] = CollectionCodec[C, T]
  given setCodec: [C[X] <: collection.Set[X], T: MCodec] => Factory[T, C[T]] => ListCodec[C[T]] = CollectionCodec[C, T]
  given listCodec: [T: MCodec] => ListCodec[List[T]] = CollectionCodec[List, T]
  given vectorCodec: [T: MCodec] => ListCodec[Vector[T]] = CollectionCodec[Vector, T]
  given indexedSeqCodec: [T: MCodec] => ListCodec[IndexedSeq[T]] = CollectionCodec[IndexedSeq, T]
  given hashSetCodec: [T: MCodec] => ListCodec[HashSet[T]] = CollectionCodec[HashSet, T]

  given arrayCodec: [T: {ClassTag, MCodec}] => ListCodec[Array[T]^{}]:
    def writeList(out: ListOutput^, value: Array[T]^{})(using Raise[WriteFailure]): Unit =
      if out.wantsDeclaredSize then out.declareSize(value.length)
      var i = 0
      while i < value.length do
        val element = value(i)
        out.writeElement(MCodec.write(_, element))
        i += 1
    def readList(in: ListInput^)(using Raise[ReadFailure]): Array[T]^{} =
      val b = Vector.newBuilder[T]
      var idx = 0
      while in.hasNext do
        val at = idx
        b += in.withElement(element => withIndex(at)(MCodec.read[T](element)))
        idx += 1
      caps.freeze(b.result().toArray)

  protected class ObjectMapCodec[K: MKeyCodec as keyCodec, V: MCodec] extends ObjectCodec[Map[K, V]]:
    def writeObject(out: ObjectOutput^, m: Map[K, V])(using Raise[WriteFailure]): Unit =
      if out.wantsDeclaredSize then out.declareSize(m.size)
      m.foreach: (key, value) =>
        out.writeField(keyCodec.writeKey(key))(MCodec.write(_, value))
    def readObject(in: ObjectInput^)(using Raise[ReadFailure]): Map[K, V] =
      val b = Map.newBuilder[K, V]
      while in.hasNext do b += in.withField(f => keyCodec.readKey(f.fieldName) -> withKey(f.fieldName)(MCodec.read[V](f)))
      b.result()

  protected class PairsMapCodec[K: MCodec, V: MCodec] extends ListCodec[Map[K, V]]:
    def writeList(out: ListOutput^, m: Map[K, V])(using Raise[WriteFailure]): Unit =
      if out.wantsDeclaredSize then out.declareSize(m.size)
      m.foreach: (key, value) =>
        out.writeElement: element =>
          val pair = element.writeList()
          pair.writeElement(MCodec.write(_, key))
          pair.writeElement(MCodec.write(_, value))
          pair.finish()
    def readList(in: ListInput^)(using Raise[ReadFailure]): Map[K, V] =
      val b = Map.newBuilder[K, V]
      var entryIdx = 0
      while in.hasNext do
        val at = entryIdx
        b += in.withElement: element =>
          val pair = element.readList()
          if !pair.hasNext then raise(ReadFailure("expected map entry key"))
          val key = pair.withElement(k => withIndex(at)(MCodec.read[K](k)))
          if !pair.hasNext then raise(ReadFailure("expected map entry value"))
          val value = pair.withElement(v => withIndex(at)(MCodec.read[V](v)))
          pair.skipRemaining()
          key -> value
        entryIdx += 1
      b.result()

  inline given mapCodec: [K: MCodec, V: MCodec] => MCodec[Map[K, V]] =
    scala.compiletime.summonFrom:
      case given MKeyCodec[K] => ObjectMapCodec()
      case _ => PairsMapCodec()

/** Fallbacks that must lose against every specific codec: a `T | Null` given otherwise matches any not-yet-inferred type. */
trait LowPriorityStdCodecs:

  /** A `T | Null` value: `null` is written and read as JSON null. In a derived product the field is also omitted when null. */
  given nullableCodec: [T: MCodec] => MCodec[T | Null] = MCodec[T].nullable
