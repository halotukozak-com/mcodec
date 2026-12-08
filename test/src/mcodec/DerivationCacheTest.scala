package halotukozak.mcodec

// capture and separation checking are off here: `Array` capture sets, `Tuple.Map` does not reduce
// https://github.com/halotukozak-com/mcodec/issues/180
// https://github.com/halotukozak-com/mcodec/issues/183

class DerivationCacheTest extends munit.FunSuite:
  case class Person(name: String, age: Int) derives MCodec

  test("derived MCodec is a single cached given (no per-use re-derivation)"):
    val a = summon[MCodec[Person]]
    val b = summon[MCodec[Person]]
    assert(a eq b, "expected the same cached instance from two summons")
