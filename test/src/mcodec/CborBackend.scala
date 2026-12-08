package halotukozak.mcodec

import language.experimental.captureChecking

// separation checking is off here: `Array` values do not conform where the code expects a plain `Array`
// (`Array[T]^{any.rd}` is not `Array[T]`) (see CAPTURE_CHECKING.md)

object CborBackend extends Backend:
  type Repr = Array[Byte]
  def encode(write: Output^ => Unit): Repr =
    val baos = new java.io.ByteArrayOutputStream
    write(new CborOutput(baos))
    baos.toByteArray.nn
  def input(repr: Repr): Input^ = new CborInput(new CborReader(repr))
