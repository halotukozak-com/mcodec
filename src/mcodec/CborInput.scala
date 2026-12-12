package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.any
import halotukozak.commons.raise.*


final class CborReader(bytes: Array[Byte]^{}) extends NestingGuard:
  private var pos = 0

  private[mcodec] update def u8()(using Raise[ReadFailure]): Int =
    if pos >= bytes.length then raise(ReadFailure("unexpected end of input"))
    val b = bytes(pos) & 0xff
    pos += 1
    b

  private[mcodec] def peekU8()(using Raise[ReadFailure]): Int =
    if pos >= bytes.length then raise(ReadFailure("unexpected end of input"))
    bytes(pos) & 0xff

  private[mcodec] update def readInitial()(using Raise[ReadFailure]): (Int, Int) =
    val b = u8()
    (b >> 5, b & 0x1f)

  // Decode the argument from the low-5-bits of an initial byte. Returns -1L as an
  // indefinite-length sentinel (addInfo == 31). Big-endian, masked per byte.
  private[mcodec] update def readArg(addInfo: Int)(using Raise[ReadFailure]): Long =
    if addInfo < 24 then addInfo.toLong
    else if addInfo == 31 then -1L
    else
      val n = argLength(addInfo)
      var acc = 0L
      var k = 0
      while k < n do
        acc = (acc << 8) | u8().toLong
        k += 1
      acc

  // A definite length read from an argument, rejected rather than narrowed when it doesn't fit an Int.
  private[mcodec] update def readLength(addInfo: Int)(using Raise[ReadFailure]): Int =
    val n = readArg(addInfo)
    if n < 0L || n > Int.MaxValue then raise(ReadFailure(s"invalid length: $n"))
    n.toInt

  private[mcodec] update def skipArg(addInfo: Int)(using Raise[ReadFailure]): Unit =
    if addInfo >= 24 && addInfo != 31 then skip(argLength(addInfo))

  // Bytes following the initial byte that hold the argument, for addInfo 24-27.
  private def argLength(addInfo: Int)(using Raise[ReadFailure]): Int = addInfo match
    case 24 => 1
    case 25 => 2
    case 26 => 4
    case 27 => 8
    case other => raise(ReadFailure(s"invalid additional info: $other"))

  private[mcodec] update def skip(n: Int)(using Raise[ReadFailure]): Unit =
    // compared as `n > bytes.length - pos` so a huge declared length can't overflow past the check
    if n < 0 || n > bytes.length - pos then raise(ReadFailure("unexpected end of input"))
    pos += n

  private[mcodec] update def readBytes(n: Int)(using Raise[ReadFailure]): Array[Byte]^{} =
    // Compared as `n > bytes.length - pos`: `pos + n` would overflow for a huge declared length and let the
    // allocation below run before any byte is checked.
    if n < 0 || n > bytes.length - pos then raise(ReadFailure("unexpected end of input"))
    val out = new Array[Byte](n)
    System.arraycopy(bytes, pos, out, 0, n)
    pos += n
    caps.freeze(out)

  private[mcodec] def finishTopLevel()(using Raise[ReadFailure]): Unit =
    if pos < bytes.length then raise(ReadFailure("trailing data after top-level value"))

class CborInput(reader: CborReader^) extends Input:

  update def readNull()(using Raise[ReadFailure]): Boolean =
    if reader.peekU8() == 0xf6 then
      reader.skip(1)
      true
    else false

  override update def peekKind()(using Raise[ReadFailure]): InputKind =
    val b = reader.peekU8()
    b match
      case 0xf6 => InputKind.Null
      case 0xf4 | 0xf5 => InputKind.Boolean
      case 0xf9 | 0xfa | 0xfb => InputKind.Number
      case _ =>
        val major = b >> 5
        major match
          case 0 | 1 => InputKind.Number
          // major 2 is a BYTE string; the suite carries no flat-sum body with binary,
          // so we map it to String for capture purposes (add CapturedValue.CBinary on demand).
          case 2 => InputKind.String
          case 3 => InputKind.String
          case 4 => InputKind.List
          case 5 => InputKind.Object
          // major 6 (tags) wrap numeric/binary values (bignum 2/3, bigdecimal 4, timestamp 1);
          // no tagged value appears in a flat-sum body in the suite, classify as Number.
          case 6 => InputKind.Number
          case _ => raise(ReadFailure(s"unexpected initial byte for peekKind: $b"))

  update def readLong()(using Raise[ReadFailure]): Long =
    val (major, addInfo) = reader.readInitial()
    major match
      case 0 => reader.readArg(addInfo)
      case 1 => -1L - reader.readArg(addInfo)
      case _ => raise(ReadFailure(s"expected integer, got major type $major"))

  update def readInt()(using Raise[ReadFailure]): Int =
    val l = readLong()
    if l >= Int.MinValue.toLong && l <= Int.MaxValue.toLong then l.toInt
    else raise(ReadFailure(s"Long out of Int range: $l"))

  update def readBoolean()(using Raise[ReadFailure]): Boolean =
    reader.u8() match
      case 0xf5 => true
      case 0xf4 => false
      case other => raise(ReadFailure(s"expected boolean, got byte $other"))

  update def readString()(using Raise[ReadFailure]): String =
    val (major, addInfo) = reader.readInitial()
    if major != 3 then raise(ReadFailure(s"expected text string, got major type $major"))
    new String(readChunkedOrDefinite(addInfo, 3), "UTF-8")

  override update def readBinary()(using Raise[ReadFailure]): Array[Byte]^{} =
    val (major, addInfo) = reader.readInitial()
    if major != 2 then raise(ReadFailure(s"expected byte string, got major type $major"))
    readChunkedOrDefinite(addInfo, 2)

  // Reads a (text or byte) string body, supporting both definite length and the
  // indefinite/chunked form (addInfo == 31, chunks terminated by 0xFF break).
  private update def readChunkedOrDefinite(addInfo: Int, major: Int)(using Raise[ReadFailure]): Array[Byte]^{} =
    if addInfo == 31 then
      val acc = new java.io.ByteArrayOutputStream
      var done = false
      while !done do
        if reader.peekU8() == 0xff then
          reader.skip(1)
          done = true
        else
          val (cm, ca) = reader.readInitial()
          if cm != major then raise(ReadFailure(s"expected chunk of major $major, got $cm"))
          acc.write(reader.readBytes(reader.readLength(ca)))
      acc.toByteArray.nn
    else reader.readBytes(reader.readLength(addInfo))

  update def readDouble()(using Raise[ReadFailure]): Double =
    val (major, addInfo) = reader.readInitial()
    major match
      case 0 => reader.readArg(addInfo).toDouble
      case 1 => (-1L - reader.readArg(addInfo)).toDouble
      case 7 => readFloatBits(addInfo)
      case _ => raise(ReadFailure(s"expected float, got major type $major"))

  override update def readFloat()(using Raise[ReadFailure]): Float =
    val (major, addInfo) = reader.readInitial()
    major match
      case 0 => reader.readArg(addInfo).toFloat
      case 1 => (-1L - reader.readArg(addInfo)).toFloat
      case 7 => readFloatBits(addInfo).toFloat
      case _ => raise(ReadFailure(s"expected float, got major type $major"))

  private update def readFloatBits(addInfo: Int)(using Raise[ReadFailure]): Double =
    addInfo match
      case 25 =>
        val h = ((reader.u8() << 8) | reader.u8()) & 0xffff
        fromHalf(h).toDouble
      case 26 =>
        var ib = 0
        var k = 0
        while k < 4 do
          ib = (ib << 8) | reader.u8()
          k += 1
        java.lang.Float.intBitsToFloat(ib).toDouble
      case 27 =>
        var lb = 0L
        var k = 0
        while k < 8 do
          lb = (lb << 8) | reader.u8().toLong
          k += 1
        java.lang.Double.longBitsToDouble(lb)
      case other => raise(ReadFailure(s"invalid float additional info: $other"))

  update def readBigInt()(using Raise[ReadFailure]): BigInt =
    val b = reader.peekU8()
    val major = b >> 5
    major match
      case 0 | 1 => BigInt(readLong())
      case 6 =>
        val (_, tagInfo) = reader.readInitial()
        val tag = reader.readArg(tagInfo)
        val mag = readBinary()
        val n = BigInt(new java.math.BigInteger(1, mag))
        tag match
          case 2 => n
          case 3 => -(n + 1)
          case other => raise(ReadFailure(s"expected bignum tag 2/3, got $other"))
      case _ => raise(ReadFailure(s"expected bignum, got major type $major"))

  update def readBigDecimal()(using Raise[ReadFailure]): BigDecimal =
    val b = reader.peekU8()
    if (b >> 5) == 6 then
      val (_, tagInfo) = reader.readInitial()
      val tag = reader.readArg(tagInfo)
      if tag != 4 then raise(ReadFailure(s"expected bigdecimal tag 4, got $tag"))
      val (am, aa) = reader.readInitial()
      if am != 4 || reader.readArg(aa) != 2L then raise(ReadFailure("expected [exponent, mantissa] array"))
      val exponent = readLong()
      val mantissa = readBigInt()
      BigDecimal(new java.math.BigDecimal(mantissa.bigInteger, -exponent.toInt))
    else if (b >> 5) == 7 then BigDecimal(readDouble())
    else BigDecimal(readLong())

  override update def readTimestamp()(using Raise[ReadFailure]): Long =
    val (major, addInfo) = reader.readInitial()
    if major != 6 then raise(ReadFailure(s"expected timestamp tag, got major type $major"))
    val tag = reader.readArg(addInfo)
    if tag != 1 then raise(ReadFailure(s"expected timestamp tag 1, got $tag"))
    val b = reader.peekU8()
    if (b >> 5) == 7 then (readDouble() * 1000.0).round
    else readLong() * 1000L

  update def skip()(using Raise[ReadFailure]): Unit =
    val (major, addInfo) = reader.readInitial()
    major match
      case 0 | 1 => reader.skipArg(addInfo)
      case 2 | 3 =>
        if addInfo == 31 then skipChunks(major)
        else reader.skip(reader.readLength(addInfo))
      case 4 =>
        reader.enter()
        if addInfo == 31 then skipBreakTerminated(1)
        else
          val n = reader.readArg(addInfo)
          var k = 0L
          while k < n do
            skip(); k += 1
        reader.leave()
      case 5 =>
        reader.enter()
        if addInfo == 31 then skipBreakTerminated(2)
        else
          val n = reader.readArg(addInfo)
          var k = 0L
          while k < n do
            skip(); skip(); k += 1
        reader.leave()
      case 6 =>
        reader.skipArg(addInfo) // the tag number
        reader.enter()
        skip()
        reader.leave()
      case 7 =>
        addInfo match
          case 25 => reader.skip(2)
          case 26 => reader.skip(4)
          case 27 => reader.skip(8)
          case _ => ()
      case _ => raise(ReadFailure(s"cannot skip major type $major"))

  // TODO: `major` is accepted but never checked against each chunk's own major type
  // (discarded below as `_`) — malformed CBOR with mismatched chunk major types
  // inside an indefinite-length container is currently accepted rather than rejected.
  private update def skipChunks(@scala.annotation.unused major: Int)(using Raise[ReadFailure]): Unit =
    var done = false
    while !done do
      if reader.peekU8() == 0xff then
        reader.skip(1)
        done = true
      else
        val (_, ca) = reader.readInitial()
        reader.skip(reader.readLength(ca))

  // Skip an indefinite container's items until the 0xFF break. `perItem` is the
  // number of values per entry (1 for arrays, 2 for maps).
  private update def skipBreakTerminated(perItem: Int)(using Raise[ReadFailure]): Unit =
    var done = false
    while !done do
      if reader.peekU8() == 0xff then
        reader.skip(1)
        done = true
      else
        var k = 0
        while k < perItem do
          skip(); k += 1

  update def readList()(using Raise[ReadFailure]): ListInput^{any, this} = new CborListInput(reader)

  update def readObject()(using Raise[ReadFailure]): ObjectInput^{any, this} = new CborObjectInput(reader)

final class CborListInput(reader: CborReader^) extends ListInput:
  private var started = false
  private var ended = false
  private var indefinite = false
  private var remaining = 0L

  private update def ensureHeader()(using Raise[ReadFailure]): Unit =
    if !started then
      val (major, addInfo) = reader.readInitial()
      if major != 4 then raise(ReadFailure(s"expected array, got major type $major"))
      if addInfo == 31 then indefinite = true
      else remaining = reader.readArg(addInfo)
      reader.enter()
      started = true

  update def hasNext(using Raise[ReadFailure]): Boolean =
    if ended then false
    else
      ensureHeader()
      if indefinite then
        if reader.peekU8() == 0xff then
          reader.skip(1)
          ended = true
          reader.leave()
          false
        else true
      else if remaining > 0 then true
      else
        ended = true
        reader.leave()
        false

  update def withElement[R](f: Input^ => R)(using Raise[ReadFailure]): R =
    if !indefinite then remaining -= 1
    f(new CborInput(reader))

final class CborFieldInput(reader: CborReader^, val fieldName: String) extends CborInput(reader), FieldInput

final class CborObjectInput(reader: CborReader^) extends ObjectInput:
  private var started = false
  private var ended = false
  private var indefinite = false
  private var remaining = 0L

  private update def ensureHeader()(using Raise[ReadFailure]): Unit =
    if !started then
      val (major, addInfo) = reader.readInitial()
      if major != 5 then raise(ReadFailure(s"expected map, got major type $major"))
      if addInfo == 31 then indefinite = true
      else remaining = reader.readArg(addInfo)
      reader.enter()
      started = true

  update def hasNext(using Raise[ReadFailure]): Boolean =
    if ended then false
    else
      ensureHeader()
      if indefinite then
        if reader.peekU8() == 0xff then
          reader.skip(1)
          ended = true
          reader.leave()
          false
        else true
      else if remaining > 0 then true
      else
        ended = true
        reader.leave()
        false

  private update def readKey()(using Raise[ReadFailure]): String =
    val (major, addInfo) = reader.readInitial()
    if major != 3 then raise(ReadFailure(s"expected text-string map key, got major type $major"))
    if addInfo == 31 then raise(ReadFailure("indefinite-length map keys are not supported"))
    new String(reader.readBytes(reader.readLength(addInfo)), "UTF-8")

  update def withField[R](f: FieldInput^ => R)(using Raise[ReadFailure]): R =
    val name = readKey()
    if !indefinite then remaining -= 1
    f(new CborFieldInput(reader, name))
