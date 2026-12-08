package halotukozak.mcodec

import language.experimental.captureChecking

// separation checking is off here: `Array` values do not conform where the code expects a plain `Array`
// (`Array[T]^{any.rd}` is not `Array[T]`) (see CAPTURE_CHECKING.md)

object BsonBackend extends Backend:
  type Repr = Array[Byte]
  def encode(write: Output^ => Unit): Repr =
    val buf = new BsonBuffer
    write(new BsonRootOutput(buf))
    buf.toByteArray.nn
  def input(repr: Repr): Input^ = new BsonRootInput(new BsonReader(repr))
