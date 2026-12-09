package halotukozak.mcodec

class FormatEntryPointsTest extends munit.FunSuite:
  case class Person(name: String, age: Int) derives MCodec

  test("Cbor.write and Cbor.read round-trip a value"):
    val p = Person("Ada", 36)
    assertEquals(Cbor.read[Person](Cbor.write(p)), p)

  test("Cbor.write matches the backend used by the format tests"):
    assertEquals(Cbor.write(1).toSeq, Seq(1.toByte))

  test("Bson.write and Bson.read round-trip a document"):
    val p = Person("Ada", 36)
    assertEquals(Bson.read[Person](Bson.write(p)), p)

  test("Bson.write rejects a top-level scalar"):
    intercept[WriteFailure](Bson.write(1)): Unit

  test("Cbor.read rejects trailing bytes"):
    intercept[ReadFailure](Cbor.read[Int](Array[Byte](1, 0))): Unit
