package halotukozak.mcodec

import language.experimental.captureChecking

import language.experimental.separationChecking

import munit.ScalaCheckSuite
import org.scalacheck.Arbitrary
import org.scalacheck.Prop.forAll

abstract class RoundTrip(backend: => Backend) extends ScalaCheckSuite:

  def roundTrip[T: {Arbitrary, MCodec as codec}](name: String): Unit = property(s"round-trip: $name"):
    forAll: (x: T) =>
      val b = backend
      val encoded = b.encode(codec.write(_, x))
      codec.read(b.input(encoded)) == x
