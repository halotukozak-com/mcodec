package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.any
import halotukozak.commons.raise.*

// Backend-agnostic, fully-materialised snapshot of an Input value, used by FlatSumCodec
// to buffer a flat object's fields and replay them (in any order) into the selected case
// body codec. The snapshot is INDEPENDENT of the live cursor: each value is
// consumed eagerly into this tree at capture time and never refers back to the source Input.

enum CapturedValue:
  case CNull
  case CString(s: String)
  case CBoolean(b: Boolean)
  case CNumber(lexeme: String)
  case CList(items: Vector[CapturedValue])
  case CObject(fields: Vector[(String, CapturedValue)])

object CapturedValue:
  // Eagerly consume one value from `in` into an independent snapshot.
  def capture(in: Input^)(using Raise[ReadFailure]): CapturedValue =
    if in.readNull() then CNull
    else
      in match
        case j: JsonInput => captureJson(j)
        case other => captureGeneric(other)

  // JSON path: peek the next significant token to pick the right typed read, then snapshot.
  private def captureJson(j: JsonInput^)(using Raise[ReadFailure]): CapturedValue =
    j.peekToken match
      case JsonToken.Obj =>
        val oi = j.readObject()
        val b = Vector.newBuilder[(String, CapturedValue)]
        while oi.hasNext do
          val f = oi.nextField()
          b += (f.fieldName -> capture(f))
        CObject(b.result())
      case JsonToken.Arr =>
        val li = j.readList()
        val b = Vector.newBuilder[CapturedValue]
        while li.hasNext do b += capture(li.nextElement())
        CList(b.result())
      case JsonToken.Str => CString(j.readString())
      case JsonToken.Bool => CBoolean(j.readSimple().readBoolean())
      case JsonToken.Num => CNumber(j.rawNumber())

  // Generic fallback: backend-neutral capture using peekKind + the public Input API. Eager (no live cursor).
  private def captureGeneric(in: Input^)(using Raise[ReadFailure]): CapturedValue =
    in.peekKind() match
      case InputKind.Null => CNull
      case InputKind.Object =>
        val oi = in.readObject()
        val b = Vector.newBuilder[(String, CapturedValue)]
        while oi.hasNext do
          val f = oi.nextField()
          b += (f.fieldName -> capture(f))
        CObject(b.result())
      case InputKind.List =>
        val li = in.readList()
        val b = Vector.newBuilder[CapturedValue]
        while li.hasNext do b += capture(li.nextElement())
        CList(b.result())
      case InputKind.String => CString(in.readSimple().readString())
      case InputKind.Boolean => CBoolean(in.readSimple().readBoolean())
      case InputKind.Number =>
        // No raw lexeme on a generic SimpleInput. BigDecimal preserves both integral and fractional
        // numbers losslessly; CapturedInput re-parses the lexeme per the consumer's typed read.
        CNumber(in.readSimple().readBigDecimal().toString)

// Replays a captured value as an Input. Simple values re-parse their snapshot lazily per the
// typed read the consumer chooses (number lexeme is re-parsed to Int/Long/Double/BigInt/BigDecimal).
class CapturedInput(value: CapturedValue) extends InputAndSimpleInput:
  import CapturedValue.*

  private def mismatch(expected: String)(using Raise[ReadFailure]): Nothing =
    raise(ReadFailure(s"expected $expected but got ${value.toString}"))

  update def readNull()(using Raise[ReadFailure]): Boolean = value == CNull
  update def readString()(using Raise[ReadFailure]): String = value match
    case CString(s) => s
    case _ => mismatch("string")
  update def readBoolean()(using Raise[ReadFailure]): Boolean = value match
    case CBoolean(b) => b
    case _ => mismatch("boolean")
  update def readInt()(using Raise[ReadFailure]): Int = value match
    case CNumber(lex) => Integer.parseInt(lex)
    case _ => mismatch("int")
  update def readLong()(using Raise[ReadFailure]): Long = value match
    case CNumber(lex) => java.lang.Long.parseLong(lex)
    case _ => mismatch("long")
  update def readDouble()(using Raise[ReadFailure]): Double = value match
    case CNumber(lex) => lex.toDouble
    case _ => mismatch("double")
  update def readBigInt()(using Raise[ReadFailure]): BigInt = value match
    case CNumber(lex) =>
      if lex.contains('.') || lex.contains('e') || lex.contains('E') then BigDecimal(lex).toBigInt else BigInt(lex)
    case _ => mismatch("bigint")
  update def readBigDecimal()(using Raise[ReadFailure]): BigDecimal = value match
    case CNumber(lex) => BigDecimal(lex)
    case _ => mismatch("bigdecimal")
  update def readList()(using Raise[ReadFailure]): ListInput^{any, this} = value match
    case CList(items) => new CapturedListInput(items)
    case _ => mismatch("list")
  update def readObject()(using Raise[ReadFailure]): ObjectInput^{any, this} = value match
    case CObject(fields) => new ReplayObjectInput(fields)
    case _ => mismatch("object")
  update def skip()(using Raise[ReadFailure]): Unit = ()
  update def peekKind()(using Raise[ReadFailure]): InputKind = value match
    case CNull => InputKind.Null
    case CString(_) => InputKind.String
    case CBoolean(_) => InputKind.Boolean
    case CNumber(_) => InputKind.Number
    case CList(_) => InputKind.List
    case CObject(_) => InputKind.Object

final class CapturedListInput(items: Vector[CapturedValue]) extends ListInput:
  private var idx = 0
  update def hasNext(using Raise[ReadFailure]): Boolean = idx < items.length
  update def nextElement()(using Raise[ReadFailure]): Input^{any, this} =
    val v = items(idx)
    idx += 1
    new CapturedInput(v)

final class CapturedFieldInput(val fieldName: String, value: CapturedValue) extends CapturedInput(value), FieldInput

final class ReplayObjectInput(fields: Vector[(String, CapturedValue)]) extends ObjectInput:
  private var idx = 0
  update def hasNext(using Raise[ReadFailure]): Boolean = idx < fields.length
  update def nextField()(using Raise[ReadFailure]): FieldInput^{any, this} =
    val (name, v) = fields(idx)
    idx += 1
    new CapturedFieldInput(name, v)
  update def getNextNamedField(name: String)(using Raise[ReadFailure]): FieldInput^{any, this} =
    val found = fields.indexWhere(_._1 == name, idx)
    if found < 0 then
      idx = fields.length
      raise(ReadFailure(s"missing field: $name"))
    idx = found + 1
    new CapturedFieldInput(name, fields(found)._2)
