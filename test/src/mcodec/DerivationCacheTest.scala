package halotukozak.mcodec

// capture checking is off here: `MCodec` derivation does not type under it; the derived tuple types carry
// capture-set variables and `Tuple.Map` cannot reduce on them (see CAPTURE_CHECKING.md)

class DerivationCacheTest extends munit.FunSuite:
  case class Person(name: String, age: Int) derives MCodec

  test("derived MCodec is a single cached given (no per-use re-derivation)"):
    val a = summon[MCodec[Person]]
    val b = summon[MCodec[Person]]
    assert(a eq b, "expected the same cached instance from two summons")
