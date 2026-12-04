package halotukozak.mcodec

// capture checking is off here: `MCodec` derivation does not type under it; the derived tuple types carry
// capture-set variables and `Tuple.Map` cannot reduce on them (see CAPTURE_CHECKING.md)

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
