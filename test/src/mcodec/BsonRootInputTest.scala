package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

class BsonRootInputTest extends munit.FunSuite:
  private def empty: BsonRootInput^ =
    new BsonRootInput(new BsonReader(Array[Byte](5, 0, 0, 0, 0).asInstanceOf[Array[Byte]^{}]))

  test("the top level of a BSON stream accepts only a document"):
    intercept[ReadFailure](empty.readString()): Unit
    intercept[ReadFailure](empty.readBoolean()): Unit
    intercept[ReadFailure](empty.readInt()): Unit
    intercept[ReadFailure](empty.readLong()): Unit
    intercept[ReadFailure](empty.readDouble()): Unit
    intercept[ReadFailure](empty.readBigInt()): Unit
    intercept[ReadFailure](empty.readBigDecimal()): Unit
    intercept[ReadFailure](empty.readList()): Unit

  test("the top level is a non-null object that can be skipped"):
    assert(!empty.readNull())
    assertEquals(empty.peekKind(), InputKind.Object)
    empty.skip()
