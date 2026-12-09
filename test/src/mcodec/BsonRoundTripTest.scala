package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import org.scalacheck.{Arbitrary, Gen}
import halotukozak.mcodec.MKeyCodec.given
import scala.collection.Factory
import scala.reflect.ClassTag

// Only object-shaped root types are exercised here: BSON requires a document at the top level
// (see BsonFormatTest "BS1"), unlike JSON/CBOR which admit any T at the root.
class BsonRoundTripTest extends RoundTrip(BsonBackend):
  given Arbitrary[Point] = Arbitrary(for
    x <- Arbitrary.arbitrary[Int]
    y <- Arbitrary.arbitrary[Int]
  yield Point(x, y))

  given Arbitrary[Double] = Arbitrary(Arbitrary.arbitrary[Double].suchThat(java.lang.Double.isFinite))

  // BSON field names are cstrings and cannot contain a NUL byte (see BsonOutput.writeCString).
  given Arbitrary[Map[String, Int]] = Arbitrary(
    Gen.mapOf(for
      k <- Arbitrary.arbitrary[String].map(_.filterNot(_ == '\u0000'))
      v <- Arbitrary.arbitrary[Int]
    yield k -> v),
  )

  // FlatShape Arbitrary — copy from FlatDiscriminatorTest (that given is scoped to its own suite).
  given Arbitrary[FlatShape] = Arbitrary(
    Gen.oneOf(
      Gen.const(FlatShape.Point),
      Arbitrary.arbitrary[Double].suchThat(java.lang.Double.isFinite).map(FlatShape.Circle(_)),
      for
        w <- Arbitrary.arbitrary[Double].suchThat(java.lang.Double.isFinite)
        h <- Arbitrary.arbitrary[Double].suchThat(java.lang.Double.isFinite)
      yield FlatShape.Rectangle(w, h),
    ),
  )

  // todo: it should be possible to be removed after https://github.com/scala/scala3/issues/27772
  given [T: ClassTag] => Factory[T, Array[T]^{}] = Array.toFactory[T](Array).asInstanceOf[Factory[T, Array[T]^{}]]

  given objectIdWrapArb: Arbitrary[BsonWrap[ObjectId]] = Arbitrary(
    Gen.containerOfN[[X] =>> Array[X]^{}, Byte](12, Arbitrary.arbitrary[Byte]).map(bytes => BsonWrap(ObjectId(bytes))),
  )
  given regexWrapArb: Arbitrary[BsonWrap[BsonRegex]] = Arbitrary(for
    p <- Gen.alphaNumStr
    o <- Gen.alphaStr
  yield BsonWrap(BsonRegex(p, o)))
  given jsCodeWrapArb: Arbitrary[BsonWrap[JsCode]] = Arbitrary(Arbitrary.arbitrary[String].map(s => BsonWrap(JsCode(s))))

  roundTrip[Point]("case class (Point)")
  roundTrip[Map[String, Int]]("map-object")
  roundTrip[FlatShape]("flat-sum (exercises peekKind/capture generalization)")
  roundTrip[BsonWrap[ObjectId]]("ObjectId (wrapped, native tag)")
  roundTrip[BsonWrap[BsonRegex]]("BsonRegex (wrapped, native tag)")
  roundTrip[BsonWrap[JsCode]]("JsCode (wrapped, native tag)")
