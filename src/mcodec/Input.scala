package halotukozak.mcodec

import language.experimental.captureChecking

// separation checking is off here: it has `var` fields in classes that do not extend `Stateful` or `Mutable` (see
// CAPTURE_CHECKING.md)

enum InputKind:
  case Null, String, Boolean, Number, List, Object

trait Input extends caps.ExclusiveCapability:
  /** Returns true (and consumes the value) if it is null, otherwise returns false and leaves the cursor. */
  def readNull(): Boolean
  def readSimple(): SimpleInput
  def readList(): ListInput
  def readObject(): ObjectInput
  def skip(): Unit
  final def skipValue(): Unit = skip()

  /**
   * Non-consuming probe of the next value's kind. Default backends that cannot peek throw; backends used for
   * flat-sum/@outOfOrder capture (JSON, CBOR) override it.
   */
  def peekKind(): InputKind = throw ReadFailure("peekKind not supported by this backend")

trait SimpleInput extends caps.ExclusiveCapability:
  def readString(): String
  def readBoolean(): Boolean
  def readInt(): Int
  def readLong(): Long
  def readDouble(): Double
  def readBigInt(): BigInt
  def readBigDecimal(): BigDecimal

  def readByte(): Byte =
    val i = readInt()
    if i >= Byte.MinValue && i <= Byte.MaxValue then i.toByte
    else throw ReadFailure(s"Int out of Byte range: $i")

  def readShort(): Short =
    val i = readInt()
    if i >= Short.MinValue && i <= Short.MaxValue then i.toShort
    else throw ReadFailure(s"Int out of Short range: $i")

  def readChar(): Char =
    val s = readString()
    if s.length == 1 then s.charAt(0)
    else throw ReadFailure(s"expected single-char string, got length ${s.length}")

  def readFloat(): Float = readDouble().toFloat

  def readTimestamp(): Long = readLong()

  def readBinary(): Array[Byte] =
    // PLATFORM-SEAM: java.util.Base64 (JVM-only; replace behind a platform seam in cross-build Phase F)
    java.util.Base64.getDecoder.nn.decode(readString()).nn

trait SequentialInput extends caps.ExclusiveCapability:
  def hasNext: Boolean
  def skipRemaining(): Unit

trait ListInput extends SequentialInput:
  /**
   * The next element. Must be fully consumed before the next `nextElement()` / `hasNext` call —
   * backends may hand back a single reused instance.
   */
  def nextElement(): Input
  def skipRemaining(): Unit = while hasNext do nextElement().skip()

trait ObjectInput extends SequentialInput:
  /**
   * The next field. The returned [[FieldInput]] must be fully consumed before the next
   * `nextField()` / `hasNext` call — backends are free to hand back a single reused instance,
   * so holding one across iteration steps is unsupported.
   */
  def nextField(): FieldInput
  def peekField(name: String): Option[FieldInput] = None
  def getNextNamedField(name: String): FieldInput
  def skipRemaining(): Unit = while hasNext do nextField().skip()

trait FieldInput extends Input:
  def fieldName: String

trait InputAndSimpleInput extends Input, SimpleInput:
  final def readSimple(): SimpleInput = this
