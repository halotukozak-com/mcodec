package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import CapturedValue.*

private def capturedJson(json: String): CapturedValue =
  CapturedValue.capture(new JsonInput(new JsonReader(json)))

private def capturedCbor(hex: String): CapturedValue =
  val bytes = hex.grouped(2).map(Integer.parseInt(_, 16).toByte).toArray.asInstanceOf[Array[Byte]^{}]
  CapturedValue.capture(new CborInput(new CborReader(bytes)))

class CapturedValueTest extends munit.FunSuite:
  private val nested = CObject(
    Vector(
      "a" -> CNull,
      "b" -> CString("x"),
      "c" -> CBoolean(true),
      "d" -> CNumber("1"),
      "e" -> CList(Vector(CNumber("2"), CObject(Vector.empty))),
    ),
  )

  test("capture keeps the shape of a JSON value"):
    assertEquals(capturedJson("""{"a":null,"b":"x","c":true,"d":1,"e":[2,{}]}"""), nested)

  test("capture keeps the shape of a CBOR value"):
    assertEquals(capturedCbor("A5" + "6161F6" + "61626178" + "6163F5" + "616401" + "61658202A0"), nested)

  test("a captured number is re-parsed by the typed read"):
    def number(lexeme: String) = new CapturedInput(CNumber(lexeme))
    assertEquals(number("7").readInt(), 7)
    assertEquals(number("7000000000").readLong(), 7000000000L)
    assertEquals(number("1.5").readDouble(), 1.5)
    assertEquals(number("123456789012345678901").readBigInt(), BigInt("123456789012345678901"))
    assertEquals(number("1.25").readBigDecimal(), BigDecimal("1.25"))

  test("captured strings and booleans are replayed"):
    assertEquals(new CapturedInput(CString("x")).readString(), "x")
    assertEquals(new CapturedInput(CBoolean(true)).readBoolean(), true)
    assert(new CapturedInput(CNull).readNull())
    assert(!new CapturedInput(CString("x")).readNull())

  test("a read of the wrong kind fails"):
    def wrong = new CapturedInput(CNull)
    intercept[ReadFailure](wrong.readString()): Unit
    intercept[ReadFailure](wrong.readBoolean()): Unit
    intercept[ReadFailure](wrong.readInt()): Unit
    intercept[ReadFailure](wrong.readLong()): Unit
    intercept[ReadFailure](wrong.readDouble()): Unit
    intercept[ReadFailure](wrong.readBigInt()): Unit
    intercept[ReadFailure](wrong.readBigDecimal()): Unit
    intercept[ReadFailure](wrong.readList()): Unit
    intercept[ReadFailure](wrong.readObject()): Unit

  test("peekKind reports the captured kind"):
    val kinds = List(CNull, CString(""), CBoolean(false), CNumber("0"), CList(Vector.empty), CObject(Vector.empty))
      .map(new CapturedInput(_).peekKind())
    assertEquals(
      kinds,
      List(InputKind.Null, InputKind.String, InputKind.Boolean, InputKind.Number, InputKind.List, InputKind.Object),
    )

  test("a captured list and object are replayed in order"):
    val list = new CapturedInput(CList(Vector(CNumber("1"), CNumber("2")))).readList()
    assertEquals(list.withElement(_.readInt()), 1)
    assertEquals(list.withElement(_.readInt()), 2)
    assert(!list.hasNext)
    val obj = new CapturedInput(CObject(Vector("a" -> CNumber("1"), "b" -> CNumber("2")))).readObject()
    assertEquals(obj.withNamedField("b")(f => f.fieldName -> f.readInt()), "b" -> 2)
    assert(!obj.hasNext)

  test("a missing named field fails and exhausts the object"):
    val obj = new CapturedInput(CObject(Vector("a" -> CNumber("1")))).readObject()
    intercept[ReadFailure](obj.withNamedField("z")(_.readInt())): Unit
    assert(!obj.hasNext)
