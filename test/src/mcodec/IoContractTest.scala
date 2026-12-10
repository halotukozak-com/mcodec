package halotukozak.mcodec

import language.experimental.captureChecking

// separation checking is off here: compiler separation failures
// https://github.com/halotukozak-com/mcodec/issues/182

import MValue.*
import halotukozak.commons.raise.*

class IoContractTest extends munit.FunSuite:

  given intCodec: MCodec[Int] = new SimpleCodec[Int]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): Int = in.readInt()
    def writeSimple(out: SimpleOutput^, v: Int)(using Raise[WriteFailure]): Unit = out.writeInt(v)

  given stringCodec: MCodec[String] = new SimpleCodec[String]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): String = in.readString()
    def writeSimple(out: SimpleOutput^, v: String)(using Raise[WriteFailure]): Unit = out.writeString(v)

  final case class Pair(a: Int, b: String)
  given pairCodec: MCodec[Pair] = new ObjectCodec[Pair]:
    def writeObject(o: ObjectOutput^, v: Pair)(using Raise[WriteFailure]): Unit =
      o.writeField("a")(intCodec.write(_, v.a))
      o.writeField("b")(stringCodec.write(_, v.b))
    def readObject(i: ObjectInput^)(using Raise[ReadFailure]): Pair =
      Pair(i.withNamedField("a")(intCodec.read(_)), i.withNamedField("b")(stringCodec.read(_)))

  private def harvest[T: MCodec as codec](v: T): MValue =
    InMemoryBackend.encode(codec.write(_, v))

  // CORE-01: Output writes null / simple / list / object

  test("CORE-01: writeNull produces MNull"):
    assertEquals(InMemoryBackend.encode(_.writeNull()), MNull)

  test("CORE-01: writeSimple int produces MInt"):
    assertEquals(harvest(42), MInt(42))

  test("CORE-01: writeList via writeElement produces MList"):
    val encoded = InMemoryBackend.encode: out =>
      val lo = out.writeList()
      lo.writeElement(intCodec.write(_, 1))
      lo.writeElement(intCodec.write(_, 2))
      lo.finish()
    assertEquals(encoded, MList(Vector(MInt(1), MInt(2))))

  test("CORE-01: writeObject via writeField+finish produces ordered MObj"):
    assertEquals(harvest(Pair(7, "x")), MObj(Vector("a" -> MInt(7), "b" -> MString("x"))))

  // CORE-02: Input reads simple, iterates fields/elements, skips

  test("CORE-02: readSimple reads back an int"):
    assertEquals(intCodec.read(InMemoryBackend.input(MInt(9))), 9)

  test("CORE-02: withElement/hasNext iterate a list"):
    val li = InMemoryBackend.input(MList(Vector(MInt(1), MInt(2), MInt(3)))).readList()
    val buf = Vector.newBuilder[Int]
    while li.hasNext do buf += li.withElement(intCodec.read(_))
    assertEquals(buf.result(), Vector(1, 2, 3))

  test("CORE-02: withField iterates object fields in order"):
    val oi = InMemoryBackend.input(MObj(Vector("a" -> MInt(1), "b" -> MString("y")))).readObject()
    oi.withField: f1 =>
      assertEquals(f1.fieldName, "a")
      assertEquals(intCodec.read(f1), 1)
    oi.withField: f2 =>
      assertEquals(f2.fieldName, "b")
      assertEquals(stringCodec.read(f2), "y")
    assert(!oi.hasNext)

  test("CORE-02: withNamedField finds a field by name and fails when it is absent"):
    val oi = InMemoryBackend.input(MObj(Vector("a" -> MInt(1), "b" -> MInt(2)))).readObject()
    assertEquals(oi.withNamedField("b")(intCodec.read(_)), 2)
    intercept[ReadFailure](oi.withNamedField("zzz")(intCodec.read(_))): Unit

  test("CORE-02: skip over an unknown nested field leaves stream readable (Pitfall B)"):
    val fields = Vector(
      "skipme" -> MObj(Vector("deep" -> MList(Vector(MInt(99))))),
      "a" -> MInt(1),
      "b" -> MString("z"),
    )
    val p = pairCodec.read(InMemoryBackend.input(MObj(fields)))
    assertEquals(p, Pair(1, "z"))

  // CORE-03 is covered by RoundTripStubTest (backend-generic property).

  // CORE-04 (Pitfall A): one reused codec instance, two distinct values

  test("CORE-04: reuse one codec instance for two distinct values"):
    val r1 = pairCodec.read(InMemoryBackend.input(harvest(Pair(1, "x"))))
    val r2 = pairCodec.read(InMemoryBackend.input(harvest(Pair(2, "y"))))
    assertEquals(r1, Pair(1, "x"))
    assertEquals(r2, Pair(2, "y"))

  test("CORE-04: same value round-trips twice identically (no state leak)"):
    val a = pairCodec.read(InMemoryBackend.input(harvest(Pair(5, "k"))))
    val b = pairCodec.read(InMemoryBackend.input(harvest(Pair(5, "k"))))
    assertEquals(a, b)

  // CORE-05: hand-written ObjectCodec on the base helpers round-trips end-to-end

  test("CORE-05: ObjectCodec[Pair] round-trips via base finish/skipRemaining"):
    assertEquals(pairCodec.read(InMemoryBackend.input(harvest(Pair(3, "q")))), Pair(3, "q"))

  // ERR-01: ReadFailure / WriteFailure

  test("ERR-01: a failing write throws WriteFailure"):
    val boom = new SimpleCodec[Int]:
      def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): Int = in.readInt()
      def writeSimple(out: SimpleOutput^, v: Int)(using Raise[WriteFailure]): Unit = throw WriteFailure("boom")
    intercept[WriteFailure](InMemoryBackend.encode(boom.write(_, 1)))

  test("ERR-01: reading a wire null for a non-null codec throws ReadFailure"):
    intercept[ReadFailure](intCodec.read(InMemoryBackend.input(MNull)))

  test("ERR-01: type-mismatch read throws ReadFailure"):
    intercept[ReadFailure](intCodec.read(InMemoryBackend.input(MString("not an int"))))

  // Pitfall B: shuffled field order

  test("Pitfall B: shuffled-field-order object round-trips"):
    val shuffled = MObj(Vector("b" -> MString("w"), "a" -> MInt(8)))
    assertEquals(pairCodec.read(InMemoryBackend.input(shuffled)), Pair(8, "w"))

  // Pitfall C: null-vs-absent are distinct paths

  test("Pitfall C: writeNull round-trips as null detection"):
    val encoded = InMemoryBackend.encode(_.writeNull())
    assert(InMemoryBackend.input(encoded).readNull())

  test("Pitfall C: omitted field is observably absent, distinct from null"):
    val onlyA = MObj(Vector("a" -> MInt(1)))
    val oi = InMemoryBackend.input(onlyA).readObject()
    oi.withField(_.skip())
    assert(!oi.hasNext)
    assert(!InMemoryBackend.input(MObj(Vector("a" -> MInt(1)))).readNull())
