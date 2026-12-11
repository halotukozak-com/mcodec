package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.any


import java.io.ByteArrayOutputStream
import halotukozak.commons.raise.*

// Growable buffer that additionally allows patching a previously-reserved int32 length
// field once the byte count it describes becomes known (BSON documents/arrays are prefixed
// by their own total length). `buf`/`count` are inherited protected fields of the JDK class.
private[mcodec] final class BsonBuffer extends ByteArrayOutputStream, caps.Mutable:
  def position: Int = count
  update def patchInt32LE(at: Int, value: Int): Unit =
    // the JDK field is untracked, so write access has to be asserted
    val bytes = buf.asInstanceOf[Array[Byte]^]
    bytes(at) = (value & 0xff).toByte
    bytes(at + 1) = ((value >>> 8) & 0xff).toByte
    bytes(at + 2) = ((value >>> 16) & 0xff).toByte
    bytes(at + 3) = ((value >>> 24) & 0xff).toByte

private def writeInt32LE(buf: BsonBuffer^, i: Int): Unit =
  buf.write(i & 0xff)
  buf.write((i >>> 8) & 0xff)
  buf.write((i >>> 16) & 0xff)
  buf.write((i >>> 24) & 0xff)

private def writeInt64LE(buf: BsonBuffer^, l: Long): Unit =
  var s = 0
  while s < 64 do
    buf.write(((l >>> s) & 0xffL).toInt)
    s += 8

private def writeDoubleLE(buf: BsonBuffer^, d: Double): Unit =
  writeInt64LE(buf, java.lang.Double.doubleToLongBits(d))

// cstring: raw UTF-8 bytes + trailing NUL. Must not itself contain an embedded NUL byte.
private def writeCString(buf: BsonBuffer^, s: String)(using Raise[WriteFailure]): Unit =
  val bytes = s.getBytes("UTF-8").nn
  if bytes.contains(0.toByte) then raise(WriteFailure(s"BSON cstring must not contain a NUL byte: $s"))
  buf.write(bytes)
  buf.write(0)

// BSON "string": int32 byte-length (including the trailing NUL) + UTF-8 bytes + trailing NUL.
private def writeBsonString(buf: BsonBuffer^, s: String): Unit =
  val bytes = s.getBytes("UTF-8").nn
  writeInt32LE(buf, bytes.length + 1)
  buf.write(bytes)
  buf.write(0)

/** Opportunistic capability for BSON-native scalar types with no cross-format equivalent. */
trait BsonExtOutput extends Output:
  update def writeObjectId(bytes: Array[Byte]^{})(using Raise[WriteFailure]): Unit
  update def writeRegexValue(pattern: String, options: String)(using Raise[WriteFailure]): Unit
  update def writeJsCode(code: String)(using Raise[WriteFailure]): Unit
  update def writeMinKey()(using Raise[WriteFailure]): Unit
  update def writeMaxKey()(using Raise[WriteFailure]): Unit

/**
 * The true top level of a BSON stream. Per the BSON spec every encoded value is a document
 * (there is no bare top-level scalar/array), so only `writeObject()` is legal here.
 */
final class BsonRootOutput(buf: BsonBuffer^) extends Output:
  update def writeNull()(using Raise[WriteFailure]): Unit = raise(WriteFailure("BSON requires a document at the top level, got null"))
  private def notADocument()(using Raise[WriteFailure]): Nothing =
    raise(WriteFailure("BSON requires a document at the top level, got a scalar value"))
  update def writeString(str: String)(using Raise[WriteFailure]): Unit = notADocument()
  update def writeBoolean(b: Boolean)(using Raise[WriteFailure]): Unit = notADocument()
  update def writeInt(i: Int)(using Raise[WriteFailure]): Unit = notADocument()
  update def writeLong(l: Long)(using Raise[WriteFailure]): Unit = notADocument()
  update def writeDouble(d: Double)(using Raise[WriteFailure]): Unit = notADocument()
  update def writeBigInt(b: BigInt)(using Raise[WriteFailure]): Unit = notADocument()
  update def writeBigDecimal(b: BigDecimal)(using Raise[WriteFailure]): Unit = notADocument()
  update def writeList()(using Raise[WriteFailure]): ListOutput^{any, this} = raise(WriteFailure("BSON requires a document at the top level, got a list/array"))
  update def writeObject()(using Raise[WriteFailure]): ObjectOutput^{any, this} = new BsonObjectOutput(buf)

// Shared document-body framing (int32 length placeholder, elements, trailing NUL, then patch
// the length once known) used identically by top-level and nested documents, and by arrays
// (a BSON array is byte-identical to a document, keyed by decimal-string index).
private def openDocument(buf: BsonBuffer^): Int =
  val start = buf.position
  writeInt32LE(buf, 0)
  start

private def closeDocument(buf: BsonBuffer^, start: Int): Unit =
  buf.write(0)
  buf.patchInt32LE(start, buf.position - start)

final class BsonObjectOutput(buf: BsonBuffer^) extends ObjectOutput:
  private val start = openDocument(buf)
  update def writeField(key: String)(write: Output^ => Unit)(using Raise[WriteFailure]): Unit =
    write(new BsonValueOutput(buf, key))
  update def finish(): Unit = closeDocument(buf, start)

final class BsonListOutput(buf: BsonBuffer^) extends ListOutput:
  private val start = openDocument(buf)
  private var idx = 0
  update def writeElement(write: Output^ => Unit): Unit =
    val key = idx.toString
    idx += 1
    write(new BsonValueOutput(buf, key))
  update def finish(): Unit = closeDocument(buf, start)

/**
 * A field/element value position. Unlike CBOR, a BSON element is `<type-tag><cstring name><payload>`
 * — the tag precedes the name, but we only learn the type once the codec calls one of the `write*`
 * methods below. So the tag + name are emitted lazily, on first write.
 */
final class BsonValueOutput(buf: BsonBuffer^, name: String) extends Output, BsonExtOutput:
  private update def tag(t: Int)(using Raise[WriteFailure]): Unit =
    buf.write(t)
    writeCString(buf, name)

  update def writeNull()(using Raise[WriteFailure]): Unit = tag(0x0a)

  update def writeList()(using Raise[WriteFailure]): ListOutput^{any, this} =
    tag(0x04)
    new BsonListOutput(buf)

  update def writeObject()(using Raise[WriteFailure]): ObjectOutput^{any, this} =
    tag(0x03)
    new BsonObjectOutput(buf)

  update def writeString(s: String)(using Raise[WriteFailure]): Unit =
    tag(0x02)
    writeBsonString(buf, s)

  update def writeBoolean(b: Boolean)(using Raise[WriteFailure]): Unit =
    tag(0x08)
    buf.write(if b then 1 else 0)

  update def writeInt(i: Int)(using Raise[WriteFailure]): Unit =
    tag(0x10)
    writeInt32LE(buf, i)

  update def writeLong(l: Long)(using Raise[WriteFailure]): Unit =
    tag(0x12)
    writeInt64LE(buf, l)

  update def writeDouble(d: Double)(using Raise[WriteFailure]): Unit =
    tag(0x01)
    writeDoubleLE(buf, d)

  // BSON has no arbitrary-precision numeric type (only int32/int64/double/Decimal128); both
  // fall back to a BSON string (type 0x02), lossless for any magnitude/scale.
  update def writeBigInt(b: BigInt)(using Raise[WriteFailure]): Unit = writeString(b.toString)
  update def writeBigDecimal(b: BigDecimal)(using Raise[WriteFailure]): Unit = writeString(b.toString)

  override update def writeBinary(bytes: Array[Byte]^{})(using Raise[WriteFailure]): Unit =
    tag(0x05)
    writeInt32LE(buf, bytes.length)
    buf.write(0x00) // generic binary subtype
    buf.write(bytes)

  // BSON UTC datetime (0x09): int64 milliseconds since the epoch — matches our epoch-millis contract exactly.
  override update def writeTimestamp(millis: Long)(using Raise[WriteFailure]): Unit =
    tag(0x09)
    writeInt64LE(buf, millis)

  update def writeObjectId(bytes: Array[Byte]^{})(using Raise[WriteFailure]): Unit =
    tag(0x07)
    buf.write(bytes)

  update def writeRegexValue(pattern: String, options: String)(using Raise[WriteFailure]): Unit =
    tag(0x0b)
    writeCString(buf, pattern)
    writeCString(buf, options)

  update def writeJsCode(code: String)(using Raise[WriteFailure]): Unit =
    tag(0x0d)
    writeBsonString(buf, code)

  update def writeMinKey()(using Raise[WriteFailure]): Unit = tag(0xff)
  update def writeMaxKey()(using Raise[WriteFailure]): Unit = tag(0x7f)
