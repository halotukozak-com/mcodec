package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking
import halotukozak.commons.raise.*

/**
 * The most digits, and the largest exponent, a `BigInt` or `BigDecimal` read from untrusted input may have. A decimal
 * such as `1e999999999` is a few bytes long but costs gigabytes as soon as anything converts or prints it, and the
 * conversion fails with an `ArithmeticException` that is not a [[ReadFailure]].
 */
inline private[mcodec] val MaxBigNumberSize = 10_000

/** Parses the text of a number into a `BigInt` or `BigDecimal`, raising a [[ReadFailure]] when it is malformed or too big. */
private[mcodec] object BigNumbers:
  def bigDecimal(text: String)(using Raise[ReadFailure]): BigDecimal =
    if text.length > MaxBigNumberSize then raise(ReadFailure(s"number has more than $MaxBigNumberSize characters"))
    val parsed =
      try new java.math.BigDecimal(text)
      catch
        case e: (NumberFormatException | ArithmeticException) => raise(ReadFailure(s"not a number: ${text.take(40)}", e))
    scaled(parsed)

  /** A decimal given as an unscaled value and a power of ten, as CBOR does: `mantissa * 10^exponent`. */
  def bigDecimal(mantissa: BigInt, exponent: Long)(using Raise[ReadFailure]): BigDecimal =
    if exponent > MaxBigNumberSize || exponent < -MaxBigNumberSize then
      raise(ReadFailure(s"decimal exponent $exponent is outside ±$MaxBigNumberSize"))
    BigDecimal(new java.math.BigDecimal(mantissa.bigInteger, -exponent.toInt))

  /** Whole numbers only: a fraction is dropped, as it always was, but `1e3` is the whole number 1000. */
  def bigInt(text: String)(using Raise[ReadFailure]): BigInt =
    if text.contains('.') || text.contains('e') || text.contains('E') then bigDecimal(text).toBigInt
    else if text.length > MaxBigNumberSize then raise(ReadFailure(s"number has more than $MaxBigNumberSize characters"))
    else
      try BigInt(text)
      catch case e: NumberFormatException => raise(ReadFailure(s"not an integer: ${text.take(40)}", e))

  private def scaled(d: java.math.BigDecimal)(using Raise[ReadFailure]): BigDecimal =
    val scale = d.scale.toLong
    if scale > MaxBigNumberSize || scale < -MaxBigNumberSize then
      raise(ReadFailure(s"decimal scale $scale is outside ±$MaxBigNumberSize"))
    BigDecimal(d)
