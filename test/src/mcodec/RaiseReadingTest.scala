package halotukozak.mcodec

import halotukozak.commons.raise.*

// Kept outside the test class: the init checker rejects the closure that `either` builds when it captures `this`
private def jsonEither[T: MCodec](s: String): Either[ReadFailure, T] = either(Json.readOrRaise[T](s))
private def jsonOption[T: MCodec](s: String): Option[T] = option(Json.readOrRaise[T](s))
private def cborEither[T: MCodec](bytes: Array[Byte]): Either[ReadFailure, T] = either(Cbor.readOrRaise[T](bytes))

private case class RaisePoint(x: Int, y: Int) derives MCodec
private case class RaiseEmail(value: String)

private val raiseEmailCodec: MCodec[RaiseEmail] =
  MCodec[String].transformedOrRaise[RaiseEmail](s =>
    ensure(s.contains('@'))("not an email: " + s)
    RaiseEmail(s),
  )(_.value)

class RaiseReadingTest extends munit.FunSuite:
  test("readOrRaise returns the value when reading succeeds"):
    assertEquals(jsonEither[RaisePoint]("""{"x":1,"y":2}"""), Right(RaisePoint(1, 2)))

  test("readOrRaise raises the ReadFailure instead of throwing it"):
    val result = jsonEither[RaisePoint]("""{"x":1}""")
    assert(result.left.exists(_.isInstanceOf[MissingField]), result)

  test("readOrRaise works with option"):
    assertEquals(jsonOption[Int]("42"), Some(42))
    assertEquals(jsonOption[Int]("\"x\""), None)

  test("readOrRaise raises for the binary formats too"):
    assert(cborEither[Int](Array[Byte](0x18)).isLeft)
    assertEquals(cborEither[Int](Cbor.write(7)), Right(7))

  test("transformedOrRaise accepts a valid value"):
    assertEquals(Json.read[RaiseEmail]("\"a@b\"")(using raiseEmailCodec), RaiseEmail("a@b"))
    assertEquals(Json.write(RaiseEmail("a@b"))(using raiseEmailCodec), "\"a@b\"")

  test("transformedOrRaise turns a raised message into a ReadFailure with that message"):
    val e = intercept[ReadFailure](Json.read[RaiseEmail]("\"nope\"")(using raiseEmailCodec))
    assert(e.getMessage.nn.contains("not an email: nope"), e.getMessage)
