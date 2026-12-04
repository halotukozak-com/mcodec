package halotukozak.mcodec

// capture checking is off here: `MCodec` derivation does not type under it; the derived tuple types carry
// capture-set variables and `Tuple.Map` cannot reduce on them (see CAPTURE_CHECKING.md)

import org.scalacheck.Arbitrary
import org.scalacheck.Arbitrary.arbitrary

class DerivationTest extends RoundTrip(JsonBackend):

  case class Person(name: String, age: Int) derives MCodec
  case class Account(owner: Person, balance: BigDecimal) derives MCodec

  given Arbitrary[Person] = Arbitrary(for
    n <- arbitrary[String]
    a <- arbitrary[Int]
  yield Person(n, a))

  given Arbitrary[Account] = Arbitrary(for
    p <- arbitrary[Person]
    b <- arbitrary[BigDecimal]
  yield Account(p, b))

  roundTrip[Person]("Person")
  roundTrip[Account]("Account (nested product)")
