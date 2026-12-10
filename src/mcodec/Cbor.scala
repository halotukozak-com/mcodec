package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import halotukozak.commons.raise.*

import java.io.ByteArrayOutputStream

object Cbor extends Format[Array[Byte]^{}]:
  def read[T: MCodec](bytes: Array[Byte]^{}): T = throwing(readOrRaise[T](bytes))

  def readOrRaise[T: MCodec as codec](bytes: Array[Byte]^{})(using Raise[ReadFailure]): T =
    val reader = new CborReader(bytes)
    val value = codec.read(new CborInput(reader))
    reader.finishTopLevel()
    value

  def write[T: MCodec](value: T): Array[Byte]^{} = throwingWrite(writeOrRaise[T](value))

  def writeOrRaise[T: MCodec as codec](value: T)(using Raise[WriteFailure]): Array[Byte]^{} =
    val out = new ByteArrayOutputStream
    codec.write(new CborOutput(out), value)
    out.toByteArray.nn
