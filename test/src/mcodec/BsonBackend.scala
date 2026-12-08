package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

object BsonBackend extends Backend:
  type Repr = Array[Byte]^{}
  def encode(write: Output^ => Unit): Repr =
    val buf = new BsonBuffer
    write(new BsonRootOutput(buf))
    buf.toByteArray.nn
  def input(repr: Repr): Input^ = new BsonRootInput(new BsonReader(repr))
