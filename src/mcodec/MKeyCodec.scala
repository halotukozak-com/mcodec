package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking
import halotukozak.commons.raise.*

trait MKeyCodec[K]:
  def writeKey(key: K): String
  def readKey(name: String)(using Raise[ReadFailure]): K

object MKeyCodec:
  def apply[K: MKeyCodec as k]: MKeyCodec[K] = k

  given MKeyCodec[String]:
    def writeKey(key: String): String = key
    def readKey(name: String)(using Raise[ReadFailure]): String = name

  given MKeyCodec[Int]:
    def writeKey(key: Int): String = key.toString
    def readKey(name: String)(using Raise[ReadFailure]): Int =
      try name.toInt
      catch case e: NumberFormatException => raise(ReadFailure(s"invalid Int key: $name", e))

  given MKeyCodec[Long]:
    def writeKey(key: Long): String = key.toString
    def readKey(name: String)(using Raise[ReadFailure]): Long =
      try name.toLong
      catch case e: NumberFormatException => raise(ReadFailure(s"invalid Long key: $name", e))

  given MKeyCodec[java.util.UUID]:
    def writeKey(key: java.util.UUID): String = key.toString
    def readKey(name: String)(using Raise[ReadFailure]): java.util.UUID =
      try java.util.UUID.fromString(name)
      catch case e: IllegalArgumentException => raise(ReadFailure(s"invalid UUID key: $name", e))

  given MKeyCodec[Boolean]:
    def writeKey(key: Boolean): String = key.toString
    def readKey(name: String)(using Raise[ReadFailure]): Boolean = name match
      case "true" => true
      case "false" => false
      case _ => raise(ReadFailure(s"invalid Boolean key: $name"))

  given MKeyCodec[Short]:
    def writeKey(key: Short): String = key.toString
    def readKey(name: String)(using Raise[ReadFailure]): Short =
      try name.toShort
      catch case e: NumberFormatException => raise(ReadFailure(s"invalid Short key: $name", e))

  given MKeyCodec[Byte]:
    def writeKey(key: Byte): String = key.toString
    def readKey(name: String)(using Raise[ReadFailure]): Byte =
      try name.toByte
      catch case e: NumberFormatException => raise(ReadFailure(s"invalid Byte key: $name", e))

  given MKeyCodec[Char]:
    def writeKey(key: Char): String = key.toString
    def readKey(name: String)(using Raise[ReadFailure]): Char =
      if name.length == 1 then name.charAt(0) else raise(ReadFailure(s"invalid Char key: $name"))

  given MKeyCodec[BigInt]:
    def writeKey(key: BigInt): String = key.toString
    def readKey(name: String)(using Raise[ReadFailure]): BigInt =
      try BigInt(name)
      catch case e: NumberFormatException => raise(ReadFailure(s"invalid BigInt key: $name", e))
