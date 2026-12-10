package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.any

import scala.annotation.switch
import halotukozak.commons.raise.*

enum JsonToken:
  case Obj, Arr, Str, Bool, Num

final class JsonReader(s: String) extends caps.Mutable:
  private var i = 0

  private def posSuffix(at: Int): String =
    var line = 1
    var lastNl = -1
    var k = 0
    val end = math.min(at, s.length)
    while k < end do
      if s.charAt(k) == '\n' then
        line += 1
        lastNl = k
      k += 1
    val col = at - lastNl
    s" (at $line:$col)"

  private update def skipWs(): Unit =
    while i < s.length &&
      ((s.charAt(i): @switch) match
        case ' ' | '\t' | '\n' | '\r' => true
        case _ => false)
    do i += 1

  private update def expect(c: Char)(using Raise[ReadFailure]): Unit =
    skipWs()
    if i >= s.length || s.charAt(i) != c then raise(ReadFailure(s"expected '$c'" + posSuffix(i)))
    i += 1

  update def readRawNumber()(using Raise[ReadFailure]): String =
    skipWs()
    val start = i
    if i < s.length && (s.charAt(i) == '-' || s.charAt(i) == '+') then i += 1
    while i < s.length && {
        val c = s.charAt(i)
        (c >= '0' && c <= '9') || c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-'
      }
    do i += 1
    if i == start then raise(ReadFailure("expected number" + posSuffix(start)))
    s.substring(start, i)

  inline private val NotFastInt = Long.MinValue

  private update def fastLong(): Long =
    val start = i
    val n = s.length
    var neg = false
    if i < n && s.charAt(i) == '-' then
      neg = true
      i += 1
    val digitsStart = i
    var acc = 0L
    while i < n && { val c = s.charAt(i); c >= '0' && c <= '9' } do
      acc = acc * 10 + (s.charAt(i) - '0')
      i += 1
    val digits = i - digitsStart
    if digits == 0 || digits > 18 || (i < n && { val c = s.charAt(i); c == '.' || c == 'e' || c == 'E' }) then
      i = start
      NotFastInt
    else if neg then -acc
    else acc

  update def readLong()(using Raise[ReadFailure]): Long =
    skipWs()
    val v = fastLong()
    if v != NotFastInt then v
    else
      val lex = readRawNumber()
      try java.lang.Long.parseLong(lex)
      catch
        case _: NumberFormatException =>
          val bd = BigDecimal(lex)
          if bd.isValidLong then bd.toLongExact else raise(ReadFailure(s"not a Long: $lex"))

  update def readInt()(using Raise[ReadFailure]): Int =
    skipWs()
    val v = fastLong()
    if v != NotFastInt then
      if v >= Int.MinValue && v <= Int.MaxValue then v.toInt
      else raise(ReadFailure(s"not an Int: $v"))
    else
      val lex = readRawNumber()
      try Integer.parseInt(lex)
      catch
        case _: NumberFormatException =>
          val bd = BigDecimal(lex)
          if bd.isValidInt then bd.toIntExact else raise(ReadFailure(s"not an Int: $lex"))

  update def readRawString()(using Raise[ReadFailure]): String =
    skipWs()
    expect('"')
    val start = i
    var j = i
    while j < s.length && { val c = s.charAt(j); c != '"' && c != '\\' } do j += 1
    if j >= s.length then raise(ReadFailure("unterminated string" + posSuffix(j)))
    if s.charAt(j) == '"' then
      i = j + 1
      return s.substring(start, j)
    val b = new StringBuilder(s.length - start)
    b.append(s, start, j)
    i = j
    var done = false
    while !done do
      if i >= s.length then raise(ReadFailure("unterminated string" + posSuffix(i)))
      val c = s.charAt(i)
      i += 1
      (c: @switch) match
        case '"' => done = true
        case '\\' =>
          if i >= s.length then raise(ReadFailure("unterminated string" + posSuffix(i)))
          val e = s.charAt(i)
          i += 1
          val unescaped = (e: @switch) match
            case '"' => '"'
            case '\\' => '\\'
            case '/' => '/'
            case 'b' => '\b'
            case 'f' => '\f'
            case 'n' => '\n'
            case 'r' => '\r'
            case 't' => '\t'
            case 'u' =>
              if i + 4 > s.length then raise(ReadFailure("truncated \\u escape" + posSuffix(i)))
              val hex = s.substring(i, i + 4)
              i += 4
              Integer.parseInt(hex, 16).toChar
            case other => raise(ReadFailure(s"invalid escape: \\$other" + posSuffix(i)))
          b.append(unescaped)
        case other => b.append(other)
    b.toString

  update def readNull(): Boolean =
    skipWs()
    if i + 4 <= s.length && s.charAt(i) == 'n' && s.charAt(i + 1) == 'u' && s.charAt(i + 2) == 'l' && s.charAt(
        i + 3,
      ) == 'l'
    then
      i += 4
      true
    else false

  update def readBoolean()(using Raise[ReadFailure]): Boolean =
    skipWs()
    if i + 4 <= s.length && s.startsWith("true", i) then
      i += 4
      true
    else if i + 5 <= s.length && s.startsWith("false", i) then
      i += 5
      false
    else raise(ReadFailure("expected boolean" + posSuffix(i)))

  update def skipValue()(using Raise[ReadFailure]): Unit =
    skipWs()
    if i >= s.length then raise(ReadFailure("unexpected end of input" + posSuffix(i)))
    (s.charAt(i): @switch) match
      case '{' => skipContainer('{', '}')
      case '[' => skipContainer('[', ']')
      case '"' => readRawString(): Unit
      case _ =>
        val c = s.charAt(i)
        if c == 't' || c == 'f' then readBoolean(): Unit
        else if c == 'n' then
          if !readNull() then raise(ReadFailure("invalid token" + posSuffix(i)))
        else readRawNumber(): Unit

  private update def skipContainer(open: Char, close: Char)(using Raise[ReadFailure]): Unit =
    expect(open)
    var depth = 1
    while depth > 0 do
      skipWs()
      if i >= s.length then raise(ReadFailure("unterminated container" + posSuffix(i)))
      val c = s.charAt(i)
      c match
        case `open` =>
          depth += 1
          i += 1
        case `close` =>
          depth -= 1
          i += 1
        case '"' => readRawString(): Unit
        case _ => i += 1

  private[mcodec] update def finishTopLevel()(using Raise[ReadFailure]): Unit =
    skipWs()
    if i < s.length then raise(ReadFailure("trailing data after top-level value" + posSuffix(i)))

  // Peek the next significant token kind WITHOUT consuming (for snapshot capture only).
  private[mcodec] update def peekToken(using Raise[ReadFailure]): JsonToken =
    skipWs()
    if i >= s.length then raise(ReadFailure("unexpected end of input" + posSuffix(i)))
    (s.charAt(i): @switch) match
      case '{' => JsonToken.Obj
      case '[' => JsonToken.Arr
      case '"' => JsonToken.Str
      case 't' | 'f' => JsonToken.Bool
      case 'n' => JsonToken.Num
      case _ => JsonToken.Num

  // package-private cursor helpers for list/object inputs
  private[mcodec] update def consume(c: Char)(using Raise[ReadFailure]): Unit = expect(c)

  private[mcodec] update def tryConsume(c: Char): Boolean =
    skipWs()
    if i < s.length && s.charAt(i) == c then
      i += 1
      true
    else false

class JsonInput(reader: JsonReader^) extends InputAndSimpleInput:
  update def readNull()(using Raise[ReadFailure]): Boolean = reader.readNull()

  update def readBoolean()(using Raise[ReadFailure]): Boolean = reader.readBoolean()

  update def readString()(using Raise[ReadFailure]): String = reader.readRawString()

  update def readInt()(using Raise[ReadFailure]): Int = reader.readInt()

  update def readLong()(using Raise[ReadFailure]): Long = reader.readLong()

  update def readDouble()(using Raise[ReadFailure]): Double = reader.readRawNumber().toDouble

  override update def readFloat()(using Raise[ReadFailure]): Float =
    if reader.peekToken == JsonToken.Str then reader.readRawString().toFloat
    else reader.readRawNumber().toFloat

  update def readBigInt()(using Raise[ReadFailure]): BigInt = BigInt(stripWholeFraction(reader.readRawNumber()))

  update def readBigDecimal()(using Raise[ReadFailure]): BigDecimal = BigDecimal(reader.readRawNumber())

  update def readList()(using Raise[ReadFailure]): ListInput^{any, this} = new JsonListInput(reader)

  update def readObject()(using Raise[ReadFailure]): ObjectInput^{any, this} = new JsonObjectInput(reader)

  update def skip()(using Raise[ReadFailure]): Unit = reader.skipValue()

  private[mcodec] update def peekToken(using Raise[ReadFailure]): JsonToken = reader.peekToken
  private[mcodec] update def rawNumber()(using Raise[ReadFailure]): String = reader.readRawNumber()

  override update def peekKind()(using Raise[ReadFailure]): InputKind = reader.peekToken match
    case JsonToken.Obj => InputKind.Object
    case JsonToken.Arr => InputKind.List
    case JsonToken.Str => InputKind.String
    case JsonToken.Bool => InputKind.Boolean
    case JsonToken.Num => InputKind.Number

  private def stripWholeFraction(lex: String): String =
    if lex.contains('.') || lex.contains('e') || lex.contains('E') then BigDecimal(lex).toBigInt.toString
    else lex

final class JsonListInput(reader: JsonReader^) extends ListInput:
  private var started = false
  private var ended = false
  private val elem = new JsonInput(reader)

  update def hasNext(using Raise[ReadFailure]): Boolean =
    if ended then false
    else if !started then
      reader.consume('[')
      started = true
      if reader.tryConsume(']') then
        ended = true
        false
      else true
    else if reader.tryConsume(',') then true
    else
      reader.consume(']')
      ended = true
      false

  update def nextElement()(using Raise[ReadFailure]): Input^{any, this} = elem

final class JsonFieldInput(reader: JsonReader^) extends JsonInput(reader), FieldInput:
  // Mutable so JsonObjectInput can reuse one instance per object; a FieldInput is only
  // valid until the next nextField()/hasNext() on its ObjectInput.
  var fieldName: String = ""

final class JsonObjectInput(reader: JsonReader^) extends ObjectInput:
  private var started = false
  private var ended = false
  private val field = new JsonFieldInput(reader)

  update def hasNext(using Raise[ReadFailure]): Boolean =
    if ended then false
    else if !started then
      reader.consume('{')
      started = true
      if reader.tryConsume('}') then
        ended = true
        false
      else true
    else if reader.tryConsume(',') then true
    else
      reader.consume('}')
      ended = true
      false

  update def nextField()(using Raise[ReadFailure]): FieldInput^{any, this} =
    val name = reader.readRawString()
    reader.consume(':')
    field.fieldName = name
    field

  update def getNextNamedField(name: String)(using Raise[ReadFailure]): FieldInput^{any, this} =
    val f = nextField()
    if f.fieldName == name then f
    else raise(ReadFailure(s"expected field '$name' but got '${f.fieldName}'"))
