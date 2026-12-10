package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import halotukozak.commons.raise.*

object Json extends Format[String]:
  def read[T: MCodec](s: String): T = throwing(readOrRaise[T](s))

  def readOrRaise[T: MCodec as codec](s: String)(using Raise[ReadFailure]): T =
    val reader = new JsonReader(s)
    val value = codec.read(new JsonInput(reader))
    reader.finishTopLevel()
    value

  def write[T: MCodec](value: T): String = throwingWrite(writeOrRaise[T](value))

  def writeOrRaise[T: MCodec as codec](value: T)(using Raise[WriteFailure]): String =
    val sb = new StringBuilder(512)
    codec.write(new JsonOutput(sb), value)
    sb.toString

  /** Like [[write]], but with `indent` spaces per nesting level and a newline between elements. */
  def writePretty[T: MCodec as codec](value: T, indent: Int = 2)(using Raise[WriteFailure]): String =
    require(indent > 0, "indent must be positive")
    val sb = new StringBuilder(512)
    codec.write(new JsonOutput(sb, indent, 0), value)
    sb.toString

  /** Reads all of `reader` and parses it. The whole input is buffered; this is not incremental. */
  def readFrom[T: MCodec](reader: java.io.Reader): T =
    val sb = new StringBuilder
    var c = reader.read()
    while c >= 0 do
      sb.append(c.toChar)
      c = reader.read()
    read[T](sb.toString)

  /** Writes the compact JSON for `value` to `writer`. The text is built in memory first. */
  def writeTo[T: MCodec](value: T, writer: java.io.Writer)(using Raise[WriteFailure]): Unit =
    writer.write(write(value))
