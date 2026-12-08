package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

object JsonBackend extends Backend:
  type Repr = String
  def encode(write: Output^ => Unit): Repr =
    val sb = new StringBuilder
    write(new JsonOutput(sb))
    sb.toString
  def input(repr: Repr): Input^ = new JsonInput(new JsonReader(repr))
