package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.any
import halotukozak.commons.raise.*

enum InputKind:
  case Null, String, Boolean, Number, List, Object

trait Input extends caps.Stateful, caps.ExclusiveCapability:
  /** Returns true (and consumes the value) if it is null, otherwise returns false and leaves the cursor. */
  update def readNull()(using Raise[ReadFailure]): Boolean
  update def readSimple()(using Raise[ReadFailure]): SimpleInput^{any, this}
  update def readList()(using Raise[ReadFailure]): ListInput^{any, this}
  update def readObject()(using Raise[ReadFailure]): ObjectInput^{any, this}
  update def skip()(using Raise[ReadFailure]): Unit

  /** Non-consuming probe of the next value's kind. Used by `@flatten` and `@outOfOrder`. */
  update def peekKind()(using Raise[ReadFailure]): InputKind

trait SimpleInput extends caps.Stateful, caps.ExclusiveCapability:
  update def readString()(using Raise[ReadFailure]): String
  update def readBoolean()(using Raise[ReadFailure]): Boolean
  update def readInt()(using Raise[ReadFailure]): Int
  update def readLong()(using Raise[ReadFailure]): Long
  update def readDouble()(using Raise[ReadFailure]): Double
  update def readBigInt()(using Raise[ReadFailure]): BigInt
  update def readBigDecimal()(using Raise[ReadFailure]): BigDecimal

  update def readByte()(using Raise[ReadFailure]): Byte =
    val i = readInt()
    if i >= Byte.MinValue && i <= Byte.MaxValue then i.toByte
    else raise(ReadFailure(s"Int out of Byte range: $i"))

  update def readShort()(using Raise[ReadFailure]): Short =
    val i = readInt()
    if i >= Short.MinValue && i <= Short.MaxValue then i.toShort
    else raise(ReadFailure(s"Int out of Short range: $i"))

  update def readChar()(using Raise[ReadFailure]): Char =
    val s = readString()
    if s.length == 1 then s.charAt(0)
    else raise(ReadFailure(s"expected single-char string, got length ${s.length}"))

  update def readFloat()(using Raise[ReadFailure]): Float = readDouble().toFloat

  update def readTimestamp()(using Raise[ReadFailure]): Long = readLong()

  update def readBinary()(using Raise[ReadFailure]): Array[Byte]^{} =
    // A fresh array nobody else holds. `caps.freeze` would say the same, but it fails under scoverage instrumentation.
    java.util.Base64.getDecoder.nn.decode(readString()).nn.asInstanceOf[Array[Byte]^{}]

trait SequentialInput extends caps.Stateful, caps.ExclusiveCapability:
  update def hasNext(using Raise[ReadFailure]): Boolean
  update def skipRemaining()(using Raise[ReadFailure]): Unit

trait ListInput extends SequentialInput:
  /**
   * The next element. Must be fully consumed before the next `nextElement()` / `hasNext` call —
   * backends may hand back a single reused instance.
   */
  update def nextElement()(using Raise[ReadFailure]): Input^{any, this}
  update def skipRemaining()(using Raise[ReadFailure]): Unit = while hasNext do nextElement().skip()

trait ObjectInput extends SequentialInput:
  /**
   * The next field. The returned [[FieldInput]] must be fully consumed before the next
   * `nextField()` / `hasNext` call — backends are free to hand back a single reused instance,
   * so holding one across iteration steps is unsupported.
   */
  update def nextField()(using Raise[ReadFailure]): FieldInput^{any, this}

  /**
   * Reads the next field inside `f`. Unlike [[nextField]], the field cannot outlive the call: capture checking rejects
   * returning it from `f` or storing it in an outer variable, so a stale field is never used by mistake.
   */
  update def withField[R](f: FieldInput^ => R)(using Raise[ReadFailure]): R = f(nextField())
  def peekField(name: String)(using Raise[ReadFailure]): Option[FieldInput^{any, this}] = None
  update def getNextNamedField(name: String)(using Raise[ReadFailure]): FieldInput^{any, this}
  update def skipRemaining()(using Raise[ReadFailure]): Unit = while hasNext do nextField().skip()

trait FieldInput extends Input:
  def fieldName: String

trait InputAndSimpleInput extends Input, SimpleInput:
  final update def readSimple()(using Raise[ReadFailure]): SimpleInput^{any, this} = this
