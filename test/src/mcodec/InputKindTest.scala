package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import halotukozak.mcodec.MKeyCodec.given

class InputKindTest extends munit.FunSuite:
  private def json(text: String): JsonInput^ = new JsonInput(new JsonReader(text))

  test("JSON peekKind classifies the next value"):
    val expected = List(
      "{}" -> InputKind.Object,
      "[]" -> InputKind.List,
      "\"\"" -> InputKind.String,
      "true" -> InputKind.Boolean,
      "1" -> InputKind.Number,
    )
    expected.foreach((text, kind) => assertEquals(json(text).peekKind(), kind, text))

  test("JSON reads every escape"):
    assertEquals(json(""""\"\\\/\b\f\n\r\t\u0041"""").readString(), "\"\\/\b\f\n\r\tA")
    intercept[ReadFailure](json(""""\x"""").readString()): Unit

  test("JSON integer reads accept an integral exponent form only"):
    assertEquals(json("1e2").readInt(), 100)
    assertEquals(json("1e2").readLong(), 100L)
    intercept[ReadFailure](json("1.5").readInt()): Unit
    intercept[ReadFailure](json("1.5").readLong()): Unit
    intercept[ReadFailure](json("3000000000").readInt()): Unit

  test("an unparsable key fails for every key type"):
    def fails[K: MKeyCodec as codec](key: String): Unit = intercept[ReadFailure](codec.readKey(key)): Unit
    fails[Int]("x")
    fails[Long]("x")
    fails[java.util.UUID]("x")
    fails[Boolean]("x")
    fails[Short]("x")
    fails[Byte]("x")
    fails[Char]("xy")
    fails[BigInt]("x")
