package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

class BigNumberLimitsTest extends munit.FunSuite, CborConv:

  test("JSON: BigInt with a huge exponent raises ReadFailure, not ArithmeticException"):
    intercept[ReadFailure](Json.read[BigInt]("1e999999999"))

  test("JSON: BigDecimal with an exponent outside Int range raises ReadFailure, not NumberFormatException"):
    intercept[ReadFailure](Json.read[BigDecimal]("1e99999999999"))

  test("JSON: BigDecimal with a huge exponent raises ReadFailure"):
    intercept[ReadFailure](Json.read[BigDecimal]("1e999999999"))

  test("JSON: BigDecimal with a huge negative exponent raises ReadFailure"):
    intercept[ReadFailure](Json.read[BigDecimal]("1e-999999999"))

  test("JSON: a number of more than 10000 characters raises ReadFailure"):
    intercept[ReadFailure](Json.read[BigInt]("9" * 10001))

  test("JSON: ordinary big numbers are still read"):
    assertEquals(Json.read[BigInt]("123456789012345678901234567890"), BigInt("123456789012345678901234567890"))
    assertEquals(Json.read[BigInt]("1e3"), BigInt(1000))
    assertEquals(Json.read[BigDecimal]("1.5e300"), BigDecimal("1.5e300"))
    assertEquals(Json.read[BigDecimal]("1e-300"), BigDecimal("1e-300"))
    assertEquals(Json.read[BigInt]("9" * 10000), BigInt("9" * 10000))

  test("CBOR: a decimal exponent outside the limit raises ReadFailure"):
    // tag 4, [exponent, mantissa]: exponent 2^32 would be read as 0 if narrowed to an Int
    intercept[ReadFailure](fromCborHex[BigDecimal]("C4821B000000010000000001"))

  test("CBOR: a decimal fraction is still read"):
    assertEquals(fromCborHex[BigDecimal]("C48221196AB3"), BigDecimal("273.15"))

  test("JSON: a string that is not a Float raises ReadFailure, not NumberFormatException"):
    intercept[ReadFailure](Json.read[Float]("\"abc\""))
