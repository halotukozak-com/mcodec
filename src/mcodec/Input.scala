package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.any

enum InputKind:
  case Null, String, Boolean, Number, List, Object

trait Input extends caps.Stateful, caps.ExclusiveCapability:
  /** Returns true (and consumes the value) if it is null, otherwise returns false and leaves the cursor. */
  update def readNull(): Boolean
  update def readSimple(): SimpleInput^{any, this}
  update def readList(): ListInput^{any, this}
  update def readObject(): ObjectInput^{any, this}
  update def skip(): Unit
  final update def skipValue(): Unit = skip()

  /**
   * Non-consuming probe of the next value's kind. Default backends that cannot peek throw; backends used for
   * flat-sum/@outOfOrder capture (JSON, CBOR) override it.
   */
  update def peekKind(): InputKind = throw ReadFailure("peekKind not supported by this backend")

trait SimpleInput extends caps.Stateful, caps.ExclusiveCapability:
  update def readString(): String
  update def readBoolean(): Boolean
  update def readInt(): Int
  update def readLong(): Long
  update def readDouble(): Double
  update def readBigInt(): BigInt
  update def readBigDecimal(): BigDecimal

  update def readByte(): Byte =
    val i = readInt()
    if i >= Byte.MinValue && i <= Byte.MaxValue then i.toByte
    else throw ReadFailure(s"Int out of Byte range: $i")

  update def readShort(): Short =
    val i = readInt()
    if i >= Short.MinValue && i <= Short.MaxValue then i.toShort
    else throw ReadFailure(s"Int out of Short range: $i")

  update def readChar(): Char =
    val s = readString()
    if s.length == 1 then s.charAt(0)
    else throw ReadFailure(s"expected single-char string, got length ${s.length}")

  update def readFloat(): Float = readDouble().toFloat

  update def readTimestamp(): Long = readLong()

  update def readBinary(): Array[Byte]^{} =
    // PLATFORM-SEAM: java.util.Base64 (JVM-only; replace behind a platform seam in cross-build Phase F)
    java.util.Base64.getDecoder.nn.decode(readString()).nn.asInstanceOf[Array[Byte]^{}]

trait SequentialInput extends caps.Stateful, caps.ExclusiveCapability:
  update def hasNext: Boolean
  update def skipRemaining(): Unit

trait ListInput extends SequentialInput:
  /**
   * The next element. Must be fully consumed before the next `nextElement()` / `hasNext` call —
   * backends may hand back a single reused instance.
   */
  update def nextElement(): Input^{any, this}
  update def skipRemaining(): Unit = while hasNext do nextElement().skip()

trait ObjectInput extends SequentialInput:
  /**
   * The next field. The returned [[FieldInput]] must be fully consumed before the next
   * `nextField()` / `hasNext` call — backends are free to hand back a single reused instance,
   * so holding one across iteration steps is unsupported.
   */
  update def nextField(): FieldInput^{any, this}

  /**
   * Reads the next field inside `f`. Unlike [[nextField]], the field cannot outlive the call: capture checking rejects
   * returning it from `f` or storing it in an outer variable, so a stale field is never used by mistake.
   */
  update def withField[R](f: FieldInput^ => R): R = f(nextField())
  def peekField(name: String): Option[FieldInput^{any, this}] = None
  update def getNextNamedField(name: String): FieldInput^{any, this}
  update def skipRemaining(): Unit = while hasNext do nextField().skip()

trait FieldInput extends Input:
  def fieldName: String

trait InputAndSimpleInput extends Input, SimpleInput:
  final update def readSimple(): SimpleInput^{any, this} = this
