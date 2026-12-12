package halotukozak.mcodec

// No capture checking here: deriving a recursive case class does not type under it, see
// https://github.com/halotukozak-com/mcodec/issues/183
case class Node(next: Option[Node]) derives MCodec

class NestingDepthTest extends munit.FunSuite, CborConv:

  private def nodes(depth: Int): String = """{"next":""" * depth + "null" + "}" * depth

  test("a recursive value nested within the limit is read"):
    assertEquals(Json.read[Node](nodes(200)).next.isDefined, true)

  // The deepest value the limit lets through must still fit on the smallest stack: JVM test threads, Scala.js, Native.
  test("a recursive value at the limit is read"):
    assertEquals(Json.read[Node](nodes(250)).next.isDefined, true)

  test("a recursive value nested beyond the limit raises ReadFailure, not StackOverflowError"):
    val e = intercept[ReadFailure](Json.read[Node](nodes(50000)))
    assert(e.getMessage.nn.contains("nesting"), e.getMessage)

  test("a deeply nested list raises ReadFailure"):
    intercept[ReadFailure](Json.read[List[List[Int]]]("[" * 50000 + "]" * 50000))

  // JSON skips an unknown value with a loop, so it needs no limit there.
  test("JSON: skipping a deeply nested unknown field does not recurse"):
    assertEquals(Json.read[Node](s"""{"x":${"[" * 50000}${"]" * 50000},"next":null}""").next, None)

  test("CBOR: a deeply nested array being skipped raises ReadFailure"):
    // one array of one element per level, then the unknown field is skipped by the derived codec
    val deep = "81" * 50000 + "00"
    intercept[ReadFailure](fromCborHex[Node]("A2" + "61" + "78" + deep + "64" + "6E657874" + "F6"))

  test("CBOR: a long chain of tags raises ReadFailure"):
    intercept[ReadFailure](fromCborHex[Node]("A2" + "6178" + "C1" * 50000 + "00" + "646E657874" + "F6"))
