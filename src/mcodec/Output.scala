package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.any
import halotukozak.commons.raise.*

trait Output extends caps.Stateful, caps.ExclusiveCapability:
  update def writeNull()(using Raise[WriteFailure]): Unit
  update def writeSimple()(using Raise[WriteFailure]): SimpleOutput^{any, this}
  update def writeList()(using Raise[WriteFailure]): ListOutput^{any, this}
  update def writeObject()(using Raise[WriteFailure]): ObjectOutput^{any, this}

trait SimpleOutput extends caps.Stateful, caps.ExclusiveCapability:
  update def writeString(str: String)(using Raise[WriteFailure]): Unit
  update def writeBoolean(b: Boolean)(using Raise[WriteFailure]): Unit
  update def writeInt(i: Int)(using Raise[WriteFailure]): Unit
  update def writeLong(l: Long)(using Raise[WriteFailure]): Unit
  update def writeDouble(d: Double)(using Raise[WriteFailure]): Unit
  update def writeBigInt(b: BigInt)(using Raise[WriteFailure]): Unit
  update def writeBigDecimal(b: BigDecimal)(using Raise[WriteFailure]): Unit

  update def writeByte(b: Byte)(using Raise[WriteFailure]): Unit = writeInt(b.toInt)

  update def writeShort(s: Short)(using Raise[WriteFailure]): Unit = writeInt(s.toInt)

  update def writeChar(c: Char)(using Raise[WriteFailure]): Unit = writeString(c.toString)

  update def writeFloat(f: Float)(using Raise[WriteFailure]): Unit = writeDouble(f.toDouble)

  update def writeTimestamp(millis: Long)(using Raise[WriteFailure]): Unit = writeLong(millis)

  update def writeBinary(bytes: Array[Byte]^{})(using Raise[WriteFailure]): Unit =
    writeString(java.util.Base64.getEncoder.nn.encodeToString(bytes).nn)

trait SequentialOutput extends caps.Stateful, caps.ExclusiveCapability:
  update def finish(): Unit
  update def declareSize(size: Int): Unit = ()
  def knownSize: Int = -1

  /**
   * Whether [[declareSize]] actually influences the output. Backends that ignore it (JSON) or
   * back-patch the length (BSON) return `false`, letting a codec skip an otherwise-wasted
   * pre-count pass; length-prefixed backends (CBOR) return `true`.
   */
  def wantsDeclaredSize: Boolean = false

trait ListOutput extends SequentialOutput:
  /** Writes the next element inside `write`. The output cannot outlive the call. */
  update def writeElement(write: Output^ => Unit): Unit

trait ObjectOutput extends SequentialOutput:
  /** Writes the field `key` inside `write`. The output cannot outlive the call. */
  update def writeField(key: String)(write: Output^ => Unit)(using Raise[WriteFailure]): Unit

trait OutputAndSimpleOutput extends Output, SimpleOutput:
  final update def writeSimple()(using Raise[WriteFailure]): SimpleOutput^{any, this} = this
