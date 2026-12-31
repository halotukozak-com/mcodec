package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import halotukozak.made.*
import halotukozak.made.annotation.optionalParam
import halotukozak.mcodec.annotation.{outOfOrder, transientDefault}
import halotukozak.commons.*
import scala.annotation.publicInBinary
import scala.quoted.*
import Derivation.frozen
import halotukozak.commons.raise.{Raise, raise}

/** The type of a branch whose type constructor is forgotten: only `hasError` and `empty` are used, on erased values. */
private[mcodec] type AnyBranch = SingletonBranch[[X] =>> Any]

trait Derivation:
  this: MCodec.type =>
  inline def deriveDispatch[T](m: Made.Of[T]): MCodec[T] = inline m match
    case pm: Made.ProductOf[T] => deriveProduct[T](pm)
    case sm: Made.SumOf[T] => deriveSum[T](sm)
    case tm: Made.TransparentOf[T] => deriveTransparent[T](tm)
    case gm: Made.SingletonOf[T] => deriveSingleton[T](gm)

  inline def deriveProduct[T](m: Made.ProductOf[T]): MCodec[T] =
    // bound to a `val`: on the `m.elems` call itself the flag columns are typed over a wildcard, with no element evidence
    val elems = m.elems
    val (optionalFlags, transientDefaultFlags, outOfOrderFlags) =
      elems.hasAnnotationsByType[(optionalParam, transientDefault, outOfOrder)]
    ProductCodec[T](
      compiletime.constValue[m.Label],
      compiletime.constValueTuple[m.ElemLabels].productIterator.asInstanceOf[Iterator[String]].toArray.frozen,
      compiletime.summonAll[Tuple.Map[m.ElemTypes, MCodec]].productIterator.asInstanceOf[Iterator[MCodec[Any]]].toArray.frozen,
      m.elems
        .mapAs[MadeFieldElem][[e] =>> Any | NotExists]([e <: MadeFieldElem] => elem => elem.default)
        .productIterator.asInstanceOf[Iterator[Any | NotExists]].toArray
        .frozen,
      optionalFlags.productIterator.asInstanceOf[Iterator[Boolean]].toArray.frozen,
      emptyBranches[m.ElemTypes].toArray.frozen,
      transientDefaultFlags.productIterator.asInstanceOf[Iterator[Boolean]].toArray.frozen,
      outOfOrderFlags.productIterator.asInstanceOf[Iterator[Boolean]].toArray.frozen,
      m.fromUnsafeArray,
      compiletime
        .constValueTuple[Tuple.Map[m.GeneratedElems, MadeElem.ExtractLabel]]
        .productIterator.asInstanceOf[Iterator[String]].toArray
        .frozen,
      m.generatedElems
        .mapAs[GeneratedMadeElem][[e] =>> T -> Any]([e <: GeneratedMadeElem] =>
          elem => outer => elem.apply(outer.asInstanceOf[elem.OuterType]),
        )
        .productIterator.asInstanceOf[Iterator[T -> Any]].toArray
        .frozen,
      compiletime
        .summonAll[Tuple.Map[Tuple.Map[m.GeneratedElems, MadeElem.ExtractOf], MCodec]]
        .productIterator.asInstanceOf[Iterator[MCodec[Any]]].toArray
        .frozen,
    )

  /** The `SingletonBranch` of each field type that has one, or `null`. It is used only for `@optionalParam` fields. */
  inline def emptyBranches[Elems <: Tuple]: List[AnyBranch | Null] =
    inline compiletime.erasedValue[Elems] match
      case _: EmptyTuple => Nil
      case _: (head *: tail) =>
        emptyBranchOf[head] :: emptyBranches[tail]

  /**
   * The `SingletonBranch` of the field type `H`: for a `T | Null` (`Null` in any position of the union) or for any
   * `F[A]` that has an instance; `null` when there is none.
   */
  inline def emptyBranchOf[H]: AnyBranch | Null = ${ Derivation.emptyBranchOfImpl[H] }

  inline def deriveSum[T](m: Made.SumOf[T]): MCodec[T] =
    inline if m.hasAnnotation[halotukozak.mcodec.annotation.stringEnum] then
      EnumStringCodec[T](
        compiletime.constValue[m.Label],
        compiletime.constValueTuple[m.ElemLabels].productIterator.asInstanceOf[Iterator[String]].toArray.frozen,
        summonOrDeriveCases[m.ElemTypes].toArray.frozen,
        m.ordinal,
      )
    else inline if m.hasAnnotation[halotukozak.mcodec.annotation.flatten] then
      val caseKey = inline m.getAnnotation[halotukozak.mcodec.annotation.flatten] match
        case f: halotukozak.mcodec.annotation.flatten => f.key
        case _ => "_case"
      FlatSumCodec[T](
        compiletime.constValue[m.Label],
        compiletime.constValueTuple[m.ElemLabels].productIterator.asInstanceOf[Iterator[String]].toArray.frozen,
        summonOrDeriveCases[m.ElemTypes].toArray.frozen,
        m.ordinal,
        caseKey,
        defaultCaseIdx(m.elems.hasAnnotations[halotukozak.mcodec.annotation.defaultCase]),
      )
    else
      NestedSumCodec[T](
        compiletime.constValue[m.Label],
        compiletime.constValueTuple[m.ElemLabels].productIterator.asInstanceOf[Iterator[String]].toArray.frozen,
        summonOrDeriveCases[m.ElemTypes].toArray.frozen,
        m.ordinal,
        defaultCaseIdx(m.elems.hasAnnotations[halotukozak.mcodec.annotation.defaultCase]),
      )

  inline def forSealedEnum[T: Made.Of as m]: MCodec[T] = inline m match
    case sm: Made.SumOf[T] =>
      val caseNames: Array[String]^{} = compiletime.constValueTuple[sm.ElemLabels].productIterator.asInstanceOf[Iterator[String]].toArray.frozen
      val values = (summonOrDeriveCases[sm.ElemTypes].toArray.map:
        case s: SingletonCodec[?] => s.value
        case _ => throw ReadFailure(s"forSealedEnum requires every case to be a singleton")).frozen
      val ordinal = sm.ordinal
      fromKeyCodec[T](using new EnumKeyCodec[T](caseNames, values, ordinal))
    case _ => compiletime.error("forSealedEnum requires a sealed trait / enum of singleton cases, not " + TypeRepr[T])

  // Compile-time guard (>1 @defaultCase is an error) + index selection.
  transparent inline def defaultCaseIdx(inline flags: Tuple): Int = inline flags match
    case _: EmptyTuple => -1
    case fs: (head *: tail) =>
      inline if compiletime.constValue[head & Boolean] then
        rejectMoreDefaults(fs.tail)
        0
      else
        inline defaultCaseIdx(fs.tail) match
          case -1 => -1
          case n => n + 1

  inline def rejectMoreDefaults(inline flags: Tuple): Unit = inline flags match
    case _: EmptyTuple => ()
    case fs: (head *: tail) =>
      inline if compiletime.constValue[head & Boolean] then compiletime.error("more than one @defaultCase in hierarchy")
      else rejectMoreDefaults(fs.tail)

  inline def summonOrDeriveCases[Elems <: Tuple]: List[MCodec[Any]] = inline compiletime.erasedValue[Elems] match {
    case _: EmptyTuple => Nil
    case _: (head *: tail) =>
      val c: MCodec[head] = compiletime.summonFrom:
        case codec: MCodec[`head`] => codec
        case _ => MCodec.derived[head]

      c.asInstanceOf[MCodec[Any]] :: summonOrDeriveCases[tail]
  }

  inline def deriveSingleton[T](m: Made.SingletonOf[T]): MCodec[T] = SingletonCodec[T](m.value)

  inline def deriveTransparent[T](m: Made.TransparentOf[T]): MCodec[T] = TransparentCodec(
    m.wrap,
    m.unwrap,
    compiletime.summonInline[MCodec[m.ElemType]],
  )

/** The key codec behind `forSealedEnum`: a case is written as its label and read back by label. */
final class EnumKeyCodec[T](
  caseNames: Array[String]^{},
  values: Array[Any]^{},
  ordinal: T -> Int,
) extends MKeyCodec[T]:
  def writeKey(key: T): String = caseNames(ordinal(key))
  def readKey(name: String)(using Raise[ReadFailure]): T =
    val idx = caseNames.indexOf(name)
    if idx < 0 then raise(ReadFailure(s"unknown case: $name"))
    else values(idx).asInstanceOf[T]

object Derivation:
  /**
   * `caps.freeze` for the code `deriveSum` inlines into user files: those files do not switch on the experimental
   * capture-checking language feature, so they cannot call `caps.freeze` themselves.
   */
  extension [A](consume array: Array[A]^) @publicInBinary private[mcodec] def frozen: Array[A]^{} = caps.freeze(array)

  def emptyBranchOfImpl[H: Type](using Quotes): Expr[AnyBranch | Null] =
    import quotes.reflect.*
    def erased(branch: Expr[SingletonBranch[?]]): Expr[AnyBranch | Null] = '{ $branch.asInstanceOf[AnyBranch] }
    // With explicit nulls `Null <:< H` holds when `H` admits `null`; `Any` does too, but it is not a `Maybe`.
    if TypeRepr.of[Null] <:< TypeRepr.of[H] && !(TypeRepr.of[Any] <:< TypeRepr.of[H]) then
      erased('{ Branch.maybeBranch })
    else
      TypeRepr.of[H].dealias match
        case AppliedType(constructor, List(_)) =>
          constructor.asType match
            case '[type f[_]; f] => Expr.summon[SingletonBranch[f]].fold('{ null })(erased)
        case _ => '{ null }
