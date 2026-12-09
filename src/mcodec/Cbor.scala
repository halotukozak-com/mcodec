package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import java.io.ByteArrayOutputStream

object Cbor extends Format[Array[Byte]^{}]:
  def read[T: MCodec as codec](bytes: Array[Byte]^{}): T =
    val reader = new CborReader(bytes)
    val value = codec.read(new CborInput(reader))
    reader.finishTopLevel()
    value

  def write[T: MCodec as codec](value: T): Array[Byte]^{} =
    val out = new ByteArrayOutputStream
    codec.write(new CborOutput(out), value)
    out.toByteArray.nn
