package halotukozak.mcodec

import language.experimental.captureChecking

// separation checking is off here: separation failure: a closure or a returned `this` hides capabilities that another
// part of the result captures (see CAPTURE_CHECKING.md)

import munit.ScalaCheckSuite
import org.scalacheck.Arbitrary
import org.scalacheck.Prop.forAll

abstract class RoundTrip(backend: => Backend) extends ScalaCheckSuite:

  def roundTrip[T: {Arbitrary, MCodec as codec}](name: String): Unit = property(s"round-trip: $name"):
    forAll: (x: T) =>
      val b = backend
      val (out, harvest) = b.output()
      codec.write(out, x)
      codec.read(b.input(harvest())) == x
