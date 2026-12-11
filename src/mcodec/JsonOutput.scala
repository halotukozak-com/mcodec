package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.any

import scala.annotation.switch
import halotukozak.commons.raise.*

// Double/Float#toString renders whole numbers as "2.0" on the JVM but "2" on Scala.js;
// this keeps the JSON output identical across platforms (and recognizably floating-point).
private def numberString(s: String): String =
  if s.contains('.') || s.contains('e') || s.contains('E') then s else s + ".0"

// java.lang.StringBuilder#append(CharSequence, Int, Int) has no counterpart on the Scala builder. A given
// rather than a top-level extension, so that calls count as returning the receiver and need no `: Unit`
private[mcodec] given StringBuilderOps: AnyRef with
  extension (sb: StringBuilder)
    def append(s: CharSequence, start: Int, end: Int): sb.type =
      sb.underlying.append(s, start, end)
      sb

inline private def needsEscape(c: Char): Boolean = c < 0x20 || c == '"' || c == '\\'

private def writeJsonString(sb: StringBuilder, s: String): Unit =
  sb.append('"')
  val n = s.length
  var i = 0
  while i < n && !needsEscape(s.charAt(i)) do i += 1
  if i == n then sb.append(s)
  else
    sb.append(s, 0, i)
    while i < n do
      val c = s.charAt(i)
      (c: @switch) match
        case '"' => sb.append("\\\"")
        case '\\' => sb.append("\\\\")
        case '\b' => sb.append("\\b")
        case '\f' => sb.append("\\f")
        case '\n' => sb.append("\\n")
        case '\r' => sb.append("\\r")
        case '\t' => sb.append("\\t")
        case _ =>
          if c < 0x20 then
            sb.append("\\u00")
            val hex = "0123456789abcdef"
            sb.append(hex.charAt((c >> 4) & 0xf))
            sb.append(hex.charAt(c & 0xf))
          else sb.append(c)
      i += 1
  sb.append('"')

private def newline(sb: StringBuilder, indent: Int, depth: Int): Unit =
  if indent > 0 then
    sb.append('\n')
    var i = indent * depth
    while i > 0 do
      sb.append(' ')
      i -= 1

/** Writes JSON into `sb`; `indent` spaces per nesting level, or compact output when it is 0. */
final class JsonOutput(sb: StringBuilder, indent: Int, depth: Int) extends OutputAndSimpleOutput:
  def this(sb: StringBuilder) = this(sb, 0, 0)

  update def writeNull()(using Raise[WriteFailure]): Unit =
    sb.append("null")

  update def writeBoolean(b: Boolean)(using Raise[WriteFailure]): Unit =
    sb.append(b)

  update def writeInt(i: Int)(using Raise[WriteFailure]): Unit =
    sb.append(i)

  update def writeLong(l: Long)(using Raise[WriteFailure]): Unit =
    sb.append(l)

  update def writeBigInt(b: BigInt)(using Raise[WriteFailure]): Unit =
    sb.append(b.toString)

  update def writeDouble(d: Double)(using Raise[WriteFailure]): Unit =
    if java.lang.Double.isFinite(d) then sb.append(numberString(d.toString))
    else
      sb.append('"')
      sb.append(d.toString)
      sb.append('"')

  override update def writeFloat(f: Float)(using Raise[WriteFailure]): Unit =
    if java.lang.Float.isFinite(f) then sb.append(numberString(f.toString))
    else
      sb.append('"')
      sb.append(f.toString)
      sb.append('"')

  update def writeBigDecimal(b: BigDecimal)(using Raise[WriteFailure]): Unit =
    sb.append(b.toString)

  update def writeString(s: String)(using Raise[WriteFailure]): Unit = writeJsonString(sb, s)

  update def writeList()(using Raise[WriteFailure]): ListOutput^{any, this} = new JsonListOutput(sb, indent, depth)

  update def writeObject()(using Raise[WriteFailure]): ObjectOutput^{any, this} = new JsonObjectOutput(sb, indent, depth)

final class JsonListOutput(sb: StringBuilder, indent: Int, depth: Int) extends ListOutput:
  def this(sb: StringBuilder) = this(sb, 0, 0)

  private var first = true
  private val elem: JsonOutput^ = new JsonOutput(sb, indent, depth + 1)

  update def writeElement(write: Output^ => Unit): Unit =
    sb.append(if first then '[' else ',')
    first = false
    newline(sb, indent, depth + 1)
    write(elem)

  update def finish(): Unit =
    if first then sb.append('[')
    else newline(sb, indent, depth)
    sb.append(']')

final class JsonObjectOutput(sb: StringBuilder, indent: Int, depth: Int) extends ObjectOutput:
  def this(sb: StringBuilder) = this(sb, 0, 0)

  private var first = true
  private val field: JsonOutput^ = new JsonOutput(sb, indent, depth + 1)

  update def writeField(key: String)(write: Output^ => Unit)(using Raise[WriteFailure]): Unit =
    sb.append(if first then '{' else ',')
    first = false
    newline(sb, indent, depth + 1)
    writeJsonString(sb, key)
    sb.append(':')
    if indent > 0 then sb.append(' ')
    write(field)

  update def finish(): Unit =
    if first then sb.append('{')
    else newline(sb, indent, depth)
    sb.append('}')
