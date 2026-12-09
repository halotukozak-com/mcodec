package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

class WithFieldTest extends munit.FunSuite:

  private def names(json: String): List[String] =
    val obj = JsonBackend.input(json).readObject()
    val acc = List.newBuilder[String]
    while obj.hasNext do
      obj.withField: f =>
        acc += f.fieldName
        f.skip()
    acc.result()

  test("withField visits every field in order"):
    assertEquals(names("""{"a":1,"b":"x","c":[1,2]}"""), List("a", "b", "c"))

  test("withField returns the result of the callback"):
    val obj = JsonBackend.input("""{"n":42}""").readObject()
    assert(obj.hasNext)
    assertEquals(obj.withField(_.readSimple().readInt()), 42)
