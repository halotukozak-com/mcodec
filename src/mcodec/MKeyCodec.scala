package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

trait MKeyCodec[K]:
  def writeKey(key: K): String
  def readKey(name: String): K

object MKeyCodec:
  def apply[K: MKeyCodec as k]: MKeyCodec[K] = k

  given MKeyCodec[String]:
    def writeKey(key: String): String = key
    def readKey(name: String): String = name

  given MKeyCodec[Int]:
    def writeKey(key: Int): String = key.toString
    def readKey(name: String): Int =
      try name.toInt
      catch case e: NumberFormatException => throw ReadFailure(s"invalid Int key: $name", e)

  given MKeyCodec[Long]:
    def writeKey(key: Long): String = key.toString
    def readKey(name: String): Long =
      try name.toLong
      catch case e: NumberFormatException => throw ReadFailure(s"invalid Long key: $name", e)

  given MKeyCodec[java.util.UUID]:
    def writeKey(key: java.util.UUID): String = key.toString
    def readKey(name: String): java.util.UUID =
      try java.util.UUID.fromString(name)
      catch case e: IllegalArgumentException => throw ReadFailure(s"invalid UUID key: $name", e)
