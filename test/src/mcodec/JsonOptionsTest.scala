package halotukozak.mcodec

class JsonOptionsTest extends munit.FunSuite:
  case class Inner(n: Int) derives MCodec
  case class Outer(name: String, items: List[Int], inner: Inner, empty: List[Int], none: Map[String, Int])
    derives MCodec

  private val sample = Outer("a", List(1, 2), Inner(7), Nil, Map.empty)

  test("writePretty indents objects and lists"):
    assertEquals(
      Json.writePretty(sample),
      """{
        |  "name": "a",
        |  "items": [
        |    1,
        |    2
        |  ],
        |  "inner": {
        |    "n": 7
        |  },
        |  "empty": [],
        |  "none": {}
        |}""".stripMargin,
    )

  test("writePretty honours the indent width"):
    assertEquals(Json.writePretty(Inner(1), 4), "{\n    \"n\": 1\n}")

  test("pretty output reads back to the same value"):
    assertEquals(Json.read[Outer](Json.writePretty(sample)), sample)

  test("writePretty rejects a non-positive indent"):
    intercept[IllegalArgumentException](Json.writePretty(Inner(1), 0)): Unit

  test("compact output is unchanged"):
    assertEquals(Json.write(sample), """{"name":"a","items":[1,2],"inner":{"n":7},"empty":[],"none":{}}""")

  test("readFrom reads a Reader and writeTo fills a Writer"):
    val w = new java.io.StringWriter
    Json.writeTo(sample, w)
    assertEquals(w.toString, Json.write(sample))
    assertEquals(Json.readFrom[Outer](new java.io.StringReader(w.toString)), sample)
