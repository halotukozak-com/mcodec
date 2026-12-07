package halotukozak.mcodec

import language.experimental.captureChecking

// separation checking is off here: compiler separation failures, mutable fields
// https://github.com/halotukozak-com/mcodec/issues/182
// https://github.com/halotukozak-com/mcodec/issues/179

import scala.annotation.switch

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

final class JsonOutput(sb: StringBuilder) extends OutputAndSimpleOutput:
  def writeNull(): Unit =
    sb.append("null")

  def writeBoolean(b: Boolean): Unit =
    sb.append(b)

  def writeInt(i: Int): Unit =
    sb.append(i)

  def writeLong(l: Long): Unit =
    sb.append(l)

  def writeBigInt(b: BigInt): Unit =
    sb.append(b.toString)

  def writeDouble(d: Double): Unit =
    if java.lang.Double.isFinite(d) then sb.append(numberString(d.toString))
    else
      sb.append('"')
      sb.append(d.toString)
      sb.append('"')

  override def writeFloat(f: Float): Unit =
    if java.lang.Float.isFinite(f) then sb.append(numberString(f.toString))
    else
      sb.append('"')
      sb.append(f.toString)
      sb.append('"')

  def writeBigDecimal(b: BigDecimal): Unit =
    sb.append(b.toString)

  def writeString(s: String): Unit = writeJsonString(sb, s)

  def writeList(): ListOutput = new JsonListOutput(sb)

  def writeObject(): ObjectOutput = new JsonObjectOutput(sb)

final class JsonListOutput(sb: StringBuilder) extends ListOutput:
  private var first = true
  private val elem = new JsonOutput(sb)

  def writeElement(): Output =
    sb.append(if first then '[' else ',')
    first = false
    elem

  def finish(): Unit =
    if first then sb.append('[')
    sb.append(']')

final class JsonObjectOutput(sb: StringBuilder) extends ObjectOutput:
  private var first = true
  private val field = new JsonOutput(sb)

  def writeField(key: String): Output =
    sb.append(if first then '{' else ',')
    first = false
    writeJsonString(sb, key)
    sb.append(':')
    field

  def finish(): Unit =
    if first then sb.append('{')
    sb.append('}')
