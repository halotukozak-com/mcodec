package halotukozak.mcodec

import language.experimental.captureChecking

import language.experimental.separationChecking
import halotukozak.commons.raise.*

class ManualApiTest extends munit.FunSuite, JsonConv:

  case class Wrap(n: Int)

  test("MANUAL-01 a hand-written codec round-trips"):
    given MCodec[Wrap]:
      def read(in: Input^)(using Raise[ReadFailure]): Wrap = Wrap(MCodec.read[Int](in))
      def write(out: Output^, w: Wrap)(using Raise[WriteFailure]): Unit = MCodec.write(out, w.n)
    assertEquals(Wrap(5).toJson, "5")
    assertEquals(fromJson[Wrap]("5"), Wrap(5))

  test("MANUAL-02 transformed round-trips"):
    given MCodec[Wrap] = MCodec[Int].transformed[Wrap](Wrap(_))(_.n)
    assertEquals(Wrap(5).toJson, "5")
    assertEquals(fromJson[Wrap]("5"), Wrap(5))

  case class Pair(a: Int, b: Int)

  private def emitJson[T](c: MCodec[T], v: T): String =
    JsonBackend.encode(c.write(_, v))

  test("SimpleCodec round-trips with bare-number wire"):
    given SimpleCodec[Wrap]:
      def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): Wrap = Wrap(in.readInt())
      def writeSimple(out: SimpleOutput^, w: Wrap)(using Raise[WriteFailure]): Unit = out.writeInt(w.n)
    assertEquals(Wrap(5).toJson, "5")
    assertEquals(fromJson[Wrap]("5"), Wrap(5))

  test("ListCodec round-trips as a positional list"):
    given ListCodec[Pair]:
      def readList(in: ListInput^)(using Raise[ReadFailure]): Pair =
        assert(in.hasNext)
        val a = in.withElement(_.readSimple().readInt())
        assert(in.hasNext)
        val b = in.withElement(_.readSimple().readInt())
        Pair(a, b)
      def writeList(out: ListOutput^, p: Pair)(using Raise[WriteFailure]): Unit =
        out.writeElement(_.writeSimple().writeInt(p.a))
        out.writeElement(_.writeSimple().writeInt(p.b))
    assertEquals(Pair(1, 2).toJson, "[1,2]")
    assertEquals(fromJson[Pair]("[1,2]"), Pair(1, 2))

  test("ObjectCodec round-trips as an object"):
    given ObjectCodec[Wrap]:
      def readObject(in: ObjectInput^)(using Raise[ReadFailure]): Wrap =
        assert(in.hasNext)
        Wrap(in.withField(_.readSimple().readInt()))
      def writeObject(out: ObjectOutput^, w: Wrap)(using Raise[WriteFailure]): Unit =
        out.writeField("n")(_.writeSimple().writeInt(w.n))
    assertEquals(Wrap(5).toJson, "{\"n\":5}")
    assertEquals(fromJson[Wrap]("{\"n\":5}"), Wrap(5))

  test("a string-keyed SimpleCodec uses a quoted-string wire"):
    given SimpleCodec[Wrap]:
      def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): Wrap = Wrap(in.readString().toInt)
      def writeSimple(out: SimpleOutput^, w: Wrap)(using Raise[WriteFailure]): Unit = out.writeString(w.n.toString)
    assertEquals(Wrap(5).toJson, "\"5\"")
    assertEquals(fromJson[Wrap]("\"5\""), Wrap(5))

  test("fromKeyCodec serializes value as the QUOTED key string"):
    import halotukozak.mcodec.MKeyCodec.given
    val c = MCodec.fromKeyCodec[Int]
    // intCodec would write `7` (bare number); fromKeyCodec writes "7" (a string)
    assertEquals(emitJson(c, 7), "\"7\"")
    assertEquals(c.read(JsonBackend.input("\"7\"")), 7)
