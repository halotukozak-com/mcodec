package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.any

trait Output extends caps.Stateful, caps.ExclusiveCapability:
  update def writeNull(): Unit
  update def writeSimple(): SimpleOutput^{any, this}
  update def writeList(): ListOutput^{any, this}
  update def writeObject(): ObjectOutput^{any, this}
  def hasMarker(marker: Marker): Boolean = false

trait SimpleOutput extends caps.Stateful, caps.ExclusiveCapability:
  update def writeString(str: String): Unit
  update def writeBoolean(b: Boolean): Unit
  update def writeInt(i: Int): Unit
  update def writeLong(l: Long): Unit
  update def writeDouble(d: Double): Unit
  update def writeBigInt(b: BigInt): Unit
  update def writeBigDecimal(b: BigDecimal): Unit

  update def writeByte(b: Byte): Unit = writeInt(b.toInt)

  update def writeShort(s: Short): Unit = writeInt(s.toInt)

  update def writeChar(c: Char): Unit = writeString(c.toString)

  update def writeFloat(f: Float): Unit = writeDouble(f.toDouble)

  update def writeTimestamp(millis: Long): Unit = writeLong(millis)

  update def writeBinary(bytes: Array[Byte]^{}): Unit =
    // PLATFORM-SEAM: java.util.Base64 (JVM-only; replace behind a platform seam in cross-build Phase F)
    writeString(java.util.Base64.getEncoder.nn.encodeToString(bytes).nn)

trait SequentialOutput extends caps.Stateful, caps.ExclusiveCapability:
  update def finish(): Unit
  update def declareSize(size: Int): Unit = ()
  def knownSize: Int = -1
  def hasMarker(marker: Marker): Boolean = false

  /**
   * Whether [[declareSize]] actually influences the output. Backends that ignore it (JSON) or
   * back-patch the length (BSON) return `false`, letting a codec skip an otherwise-wasted
   * pre-count pass; length-prefixed backends (CBOR) return `true`.
   */
  def wantsDeclaredSize: Boolean = false

trait ListOutput extends SequentialOutput:
  update def writeElement(): Output^{any, this}

trait ObjectOutput extends SequentialOutput:
  update def writeField(key: String): Output^{any, this}

trait OutputAndSimpleOutput extends Output, SimpleOutput:
  final update def writeSimple(): SimpleOutput^{any, this} = this
