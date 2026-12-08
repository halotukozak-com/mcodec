package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

object CborBackend extends Backend:
  type Repr = Array[Byte]^{}
  def encode(write: Output^ => Unit): Repr =
    val baos = new java.io.ByteArrayOutputStream
    write(new CborOutput(baos))
    baos.toByteArray.nn
  def input(repr: Repr): Input^ = new CborInput(new CborReader(repr))
