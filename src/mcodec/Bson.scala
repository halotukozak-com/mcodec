package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import halotukozak.commons.raise.*

/** BSON has no bare top-level scalar or array: the root value must be a document, so `T` must encode as an object. */
object Bson extends Format[Array[Byte]^{}]:
  def read[T: MCodec](bytes: Array[Byte]^{}): T = throwing(readOrRaise[T](bytes))

  def readOrRaise[T: MCodec as codec](bytes: Array[Byte]^{})(using Raise[ReadFailure]): T =
    val reader = new BsonReader(bytes)
    val value = codec.read(new BsonRootInput(reader))
    reader.finishTopLevel()
    value

  def write[T: MCodec](value: T): Array[Byte]^{} = throwingWrite(writeOrRaise[T](value))

  def writeOrRaise[T: MCodec as codec](value: T)(using Raise[WriteFailure]): Array[Byte]^{} =
    val buf = new BsonBuffer
    codec.write(new BsonRootOutput(buf), value)
    buf.toByteArray.nn
