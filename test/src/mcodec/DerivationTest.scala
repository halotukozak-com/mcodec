package halotukozak.mcodec

// capture and separation checking are off here: `Array` capture sets, `Tuple.Map` does not reduce
// https://github.com/halotukozak-com/mcodec/issues/180
// https://github.com/halotukozak-com/mcodec/issues/183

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
