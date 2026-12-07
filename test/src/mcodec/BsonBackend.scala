package halotukozak.mcodec

import language.experimental.captureChecking

// separation checking is off here: `Array` capture sets
// https://github.com/halotukozak-com/mcodec/issues/180

object BsonBackend extends Backend:
  type Repr = Array[Byte]
  def output(): (Output, () => Repr) =
    val buf = new BsonBuffer
    (new BsonRootOutput(buf), () => buf.toByteArray.nn)
  def input(repr: Repr): Input = new BsonRootInput(new BsonReader(repr))
