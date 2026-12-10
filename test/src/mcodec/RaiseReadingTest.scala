package halotukozak.mcodec

import halotukozak.commons.raise.*

// Outside the test class: the init checker rejects the closure that `either` builds when it captures `this`
private def jsonEither[T: MCodec](s: String): Either[ReadFailure, T] = either(Json.readOrRaise[T](s))
private def jsonOption[T: MCodec](s: String): Option[T] = option(Json.readOrRaise[T](s))
private def cborEither[T: MCodec](bytes: Array[Byte]): Either[ReadFailure, T] = either(Cbor.readOrRaise[T](bytes))

private case class RaisePoint(x: Int, y: Int) derives MCodec
private case class RaiseLine(from: RaisePoint, to: RaisePoint) derives MCodec
private case class RaiseEmail(value: String)

private val raiseEmailCodec: MCodec[RaiseEmail] =
  MCodec[String].transformed[RaiseEmail](s =>
    ensure(s.contains('@'))(ReadFailure("not an email: " + s))
    RaiseEmail(s),
  )(_.value)

class RaiseReadingTest extends munit.FunSuite:
  test("readOrRaise returns the value when reading succeeds"):
    assertEquals(jsonEither[RaisePoint]("""{"x":1,"y":2}"""), Right(RaisePoint(1, 2)))

  test("a failure is raised, not thrown, and keeps its type"):
    val result = jsonEither[RaisePoint]("""{"x":1}""")
    assert(result.left.exists(_.isInstanceOf[MissingField]), result)

  test("a nested failure carries the full path and the root type"):
    val failure = jsonEither[RaiseLine]("""{"from":{"x":1,"y":2},"to":{"x":3}}""").left.toOption.get
    assertEquals(failure.path, List(PathSegment.Field("to")))
    assert(failure.getMessage.nn.contains("to"), failure.getMessage)

  test("a failure inside a list element carries the index"):
    val failure = jsonEither[List[RaisePoint]]("""[{"x":1,"y":2},{"x":3}]""").left.toOption.get
    assertEquals(failure.path, List(PathSegment.Index(1)))

  test("option turns a failure into None"):
    assertEquals(jsonOption[Int]("42"), Some(42))
    assertEquals(jsonOption[Int]("\"x\""), None)

  test("the binary formats raise too"):
    assert(cborEither[Int](Array[Byte](0x18)).isLeft)
    assertEquals(cborEither[Int](Cbor.write(7)), Right(7))

  test("Json.read still throws the same failure"):
    intercept[MissingField](Json.read[RaisePoint]("""{"x":1}"""))

  test("transformed lets onRead raise a ReadFailure"):
    assertEquals(Json.read[RaiseEmail]("\"a@b\"")(using raiseEmailCodec), RaiseEmail("a@b"))
    val e = intercept[ReadFailure](Json.read[RaiseEmail]("\"nope\"")(using raiseEmailCodec))
    assert(e.getMessage.nn.contains("not an email: nope"), e.getMessage)

  test("a raise from onRead reaches an enclosing either with its own message"):
    val failure = jsonEither[RaiseEmail]("\"nope\"")(using raiseEmailCodec).left.toOption.get
    assert(failure.getMessage.nn.contains("not an email: nope"), failure.getMessage)
    assert(!failure.getMessage.nn.contains("onRead conversion failed"), failure.getMessage)

  test("a raise from the wrapped codec is not taken for a failure of onRead"):
    val codec = MCodec[Int].transformed[Int](identity)(identity)
    val failure = jsonEither[Int]("\"x\"")(using codec).left.toOption.get
    assert(!failure.getMessage.nn.contains("onRead conversion failed"), failure.getMessage)
