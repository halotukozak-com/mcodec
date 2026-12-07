package halotukozak.mcodec

import language.experimental.captureChecking

// separation checking is off here: `Array` capture sets
// https://github.com/halotukozak-com/mcodec/issues/180

object CborBackend extends Backend:
  type Repr = Array[Byte]
  def output(): (Output, () => Repr) =
    val baos = new java.io.ByteArrayOutputStream
    (new CborOutput(baos), () => baos.toByteArray.nn)
  def input(repr: Repr): Input = new CborInput(new CborReader(repr))
