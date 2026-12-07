package halotukozak.mcodec

// capture and separation checking are off here: `Array` capture sets, `Tuple.Map` does not reduce
// https://github.com/halotukozak-com/mcodec/issues/180
// https://github.com/halotukozak-com/mcodec/issues/183

import halotukozak.made.annotation.optionalParam

class OptionFieldOmitTest extends munit.FunSuite, JsonConv:

  case class P(@optionalParam o: Option[Int]) derives MCodec
  case class Bare(o: Option[Int]) derives MCodec

  test("@optionalParam Option field absent reads as None"):
    assertEquals(fromJson[P]("{}"), P(None))

  test("present Option field reads as Some"):
    assertEquals(fromJson[P]("{\"o\":3}"), P(Some(3)))

  test("present Option field writes value"):
    assertEquals(P(Some(3)).toJson, "{\"o\":3}")

  test("@optionalParam None is omitted on write"):
    assertEquals(P(None).toJson, "{}")

  test("a bare Option field is not optional: None is written and the field is required"):
    assertEquals(Bare(None).toJson, "{\"o\":null}")
    intercept[MissingField](fromJson[Bare]("{}"))
