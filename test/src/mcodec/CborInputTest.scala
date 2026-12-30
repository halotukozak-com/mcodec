package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

private def cborBytes(hex: String): Array[Byte]^{} =
  hex.grouped(2).map(Integer.parseInt(_, 16).toByte).toArray.asInstanceOf[Array[Byte]^{}]

class CborInputTest extends munit.FunSuite:
  private def input(hex: String): CborInput^ = new CborInput(new CborReader(cborBytes(hex)))

  private def assertSkips(hex: String): Unit =
    val reader = new CborReader(cborBytes(hex))
    new CborInput(reader).skip()
    reader.finishTopLevel()

  test("skip consumes a whole value of every kind"):
    List(
      "17",
      "3903E8", // integers
      "43010203",
      "626869", // definite strings
      "5F420102FF",
      "7F626869FF", // chunked strings
      "820102",
      "9F0102FF", // arrays
      "A1616101",
      "BF616101FF", // maps
      "C11A00000001", // tagged
      "F93C00",
      "FA3F800000",
      "FB3FF0000000000000",
      "F5",
      "F6", // simple values and floats
    ).foreach(assertSkips(_))

  test("peekKind classifies the next value without consuming it"):
    val expected = List(
      "F6" -> InputKind.Null,
      "F5" -> InputKind.Boolean,
      "F93C00" -> InputKind.Number,
      "01" -> InputKind.Number,
      "20" -> InputKind.Number,
      "40" -> InputKind.String,
      "60" -> InputKind.String,
      "80" -> InputKind.List,
      "A0" -> InputKind.Object,
      "C100" -> InputKind.Number,
    )
    expected.foreach((hex, kind) => assertEquals(input(hex).peekKind(), kind, hex))
    intercept[ReadFailure](input("FF").peekKind()): Unit

  test("floating point reads accept integers and every float width"):
    assertEquals(input("05").readDouble(), 5.0)
    assertEquals(input("24").readDouble(), -5.0)
    assertEquals(input("05").readFloat(), 5.0f)
    assertEquals(input("24").readFloat(), -5.0f)
    assertEquals(input("F93C00").readDouble(), 1.0)
    assertEquals(input("F93C00").readFloat(), 1.0f)

  test("timestamp reads tag 1 as milliseconds"):
    assertEquals(input("C102").readTimestamp(), 2000L)
    assertEquals(input("C1F93E00").readTimestamp(), 1500L)

  test("a value of the wrong shape fails"):
    intercept[ReadFailure](input("1C").readLong()): Unit
    intercept[ReadFailure](input("60").readLong()): Unit
    intercept[ReadFailure](input("1AFFFFFFFF").readInt()): Unit
    intercept[ReadFailure](input("00").readBoolean()): Unit
    intercept[ReadFailure](input("60").readDouble()): Unit
    intercept[ReadFailure](input("60").readFloat()): Unit
    intercept[ReadFailure](input("F8").readDouble()): Unit
    intercept[ReadFailure](input("60").readBigInt()): Unit
    intercept[ReadFailure](input("C54101").readBigInt()): Unit
    intercept[ReadFailure](input("00").readTimestamp()): Unit
    intercept[ReadFailure](input("C202").readTimestamp()): Unit
