package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

object JsonBackend extends Backend:
  type Repr = String
  def output(): (Output, () => Repr) =
    val sb = new StringBuilder
    (new JsonOutput(sb), () => sb.toString)
  def input(repr: Repr): Input = new JsonInput(new JsonReader(repr))
