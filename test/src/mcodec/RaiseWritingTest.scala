package halotukozak.mcodec

import halotukozak.commons.raise.*

// Outside the test class: the init checker rejects the closure that `either` builds when it captures `this`
private def writeBsonEither[T: MCodec](value: T): Either[WriteFailure, Array[Byte]] = either(Bson.write[T](value))
private def writeJsonEither[T: MCodec](value: T): Either[WriteFailure, String] = either(Json.write[T](value))

private case class WritePoint(x: Int, y: Int) derives MCodec
private case class WriteNul(@halotukozak.made.annotation.name("a\u0000b") v: Int) derives MCodec

class RaiseWritingTest extends munit.FunSuite:
  test("write returns the value when writing succeeds"):
    assertEquals(writeJsonEither(WritePoint(1, 2)), Right("""{"x":1,"y":2}"""))

  test("BSON rejects a scalar at the top level with a raised failure"):
    val result = writeBsonEither(1)
    assert(result.left.exists(_.getMessage.nn.contains("document")), result)

  test("BSON raises for a field name that contains a NUL byte"):
    val result = writeBsonEither(WriteNul(1))
    assert(result.left.exists(_.getMessage.nn.contains("NUL")), result)

  test("a Raise that throws makes write throw the same failure"):
    intercept[WriteFailure](Bson.write(1)): Unit
    intercept[WriteFailure](Bson.write(WriteNul(1))): Unit

  test("a value that cannot be written is not mistaken for a conversion failure"):
    val failing = MCodec[Int].transformed[String](_.toString)(_ => throw IllegalStateException("boom"))
    val e = intercept[WriteFailure](Json.write("x")(using failing))
    assert(e.getMessage.nn.contains("onWrite conversion failed"), e.getMessage)
