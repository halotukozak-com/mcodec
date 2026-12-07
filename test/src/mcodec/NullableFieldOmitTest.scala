package halotukozak.mcodec

// capture and separation checking are off here: `Array` capture sets, `Tuple.Map` does not reduce
// https://github.com/halotukozak-com/mcodec/issues/180
// https://github.com/halotukozak-com/mcodec/issues/183

import halotukozak.made.annotation.optionalParam
import halotukozak.mcodec.annotation.transientDefault

class NullableFieldOmitTest extends munit.FunSuite, JsonConv:

  case class P(a: String, @optionalParam o: Int | Null) derives MCodec
  case class Bare(a: String, o: Int | Null) derives MCodec
  case class Q(a: String, @optionalParam s: String | Null = null) derives MCodec
  case class R(a: String, @transientDefault s: String | Null = "x") derives MCodec
  case class N(@optionalParam inner: P | Null) derives MCodec

  test("T | Null field absent reads as null"):
    assertEquals(fromJson[P]("""{"a":"k"}"""), P("k", null))

  test("explicit JSON null reads as null"):
    assertEquals(fromJson[P]("""{"a":"k","o":null}"""), P("k", null))

  test("present T | Null field reads the value"):
    assertEquals(fromJson[P]("""{"a":"k","o":3}"""), P("k", 3))

  test("null T | Null field is omitted on write"):
    assertEquals(P("k", null).toJson, """{"a":"k"}""")

  test("present T | Null field is written"):
    assertEquals(P("k", 3).toJson, """{"a":"k","o":3}""")

  test("null default is honoured and omitted"):
    assertEquals(fromJson[Q]("""{"a":"k"}"""), Q("k", null))
    assertEquals(Q("k", null).toJson, """{"a":"k"}""")

  test("a non-null default still reads when missing"):
    assertEquals(fromJson[R]("""{"a":"k"}"""), R("k", "x"))

  test("nested nullable product"):
    assertEquals(N(null).toJson, "{}")
    assertEquals(fromJson[N]("{}"), N(null))
    assertEquals(N(P("k", null)).toJson, """{"inner":{"a":"k"}}""")

  test("a bare T | Null field is not optional: null is written and the field is required"):
    assertEquals(Bare("k", null).toJson, """{"a":"k","o":null}""")
    intercept[MissingField](fromJson[Bare]("""{"a":"k"}"""))

  test("a plain non-null field is still required"):
    case class S(a: String) derives MCodec
    intercept[Exception](fromJson[S]("{}"))
