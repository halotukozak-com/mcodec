package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking
import halotukozak.commons.raise.*

class RoundTripStubTest extends RoundTrip(InMemoryBackend):

  given MCodec[Int] = new SimpleCodec[Int]:
    def readSimple(in: Input^)(using Raise[ReadFailure]): Int = in.readInt()
    def writeSimple(out: Output^, v: Int)(using Raise[WriteFailure]): Unit = out.writeInt(v)

  roundTrip[Int]("Int")
