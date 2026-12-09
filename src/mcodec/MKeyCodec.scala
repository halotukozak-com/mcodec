package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

trait MKeyCodec[K]:
  def writeKey(key: K): String
  def readKey(name: String): K

object MKeyCodec:
  def apply[K: MKeyCodec as k]: MKeyCodec[K] = k

  def create[K](w: K => String, r: String => K): MKeyCodec[K]^{w, r} = new:
    def writeKey(key: K): String = w(key)
    def readKey(name: String): K = r(name)

  given MKeyCodec[String] = create(identity, identity)

  given MKeyCodec[Int] = create(
    _.toString,
    s =>
      try s.toInt
      catch case e: NumberFormatException => throw ReadFailure(s"invalid Int key: $s", e),
  )

  given MKeyCodec[Long] = create(
    _.toString,
    s =>
      try s.toLong
      catch case e: NumberFormatException => throw ReadFailure(s"invalid Long key: $s", e),
  )

  given MKeyCodec[java.util.UUID] = create(
    _.toString,
    s =>
      try java.util.UUID.fromString(s)
      catch case e: IllegalArgumentException => throw ReadFailure(s"invalid UUID key: $s", e),
  )

  given MKeyCodec[Boolean] = create(
    _.toString,
    {
      case "true" => true
      case "false" => false
      case s => throw ReadFailure(s"invalid Boolean key: $s")
    },
  )

  given MKeyCodec[Short] = create(
    _.toString,
    s =>
      try s.toShort
      catch case e: NumberFormatException => throw ReadFailure(s"invalid Short key: $s", e),
  )

  given MKeyCodec[Byte] = create(
    _.toString,
    s =>
      try s.toByte
      catch case e: NumberFormatException => throw ReadFailure(s"invalid Byte key: $s", e),
  )

  given MKeyCodec[Char] = create(
    _.toString,
    s => if s.length == 1 then s.charAt(0) else throw ReadFailure(s"invalid Char key: $s"),
  )

  given MKeyCodec[BigInt] = create(
    _.toString,
    s =>
      try BigInt(s)
      catch case e: NumberFormatException => throw ReadFailure(s"invalid BigInt key: $s", e),
  )
