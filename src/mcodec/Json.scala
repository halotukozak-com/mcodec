package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

object Json extends Format[String]:
  def read[T: MCodec as codec](s: String): T =
    val reader = new JsonReader(s)
    val value = codec.read(new JsonInput(reader))
    reader.finishTopLevel()
    value

  def write[T: MCodec as codec](value: T): String =
    val sb = new StringBuilder(512)
    codec.write(new JsonOutput(sb), value)
    sb.toString
