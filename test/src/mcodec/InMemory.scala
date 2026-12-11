package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking
import caps.any

// Test-only in-memory Input/Output fixture proving the Plan-01 contract.
// NOT shipped library API. The real backend is JSON.

enum MValue:
  case MNull
  case MString(s: String)
  case MInt(i: Int)
  case MLong(l: Long)
  case MDouble(d: Double)
  case MBool(b: Boolean)
  case MBigInt(b: BigInt)
  case MBigDecimal(b: BigDecimal)
  case MList(items: Vector[MValue])
  case MObj(fields: Vector[(String, MValue)])

import MValue.*
import halotukozak.commons.raise.*

final class InMemoryOutput(sink: MValue => Unit) extends OutputAndSimpleOutput:
  update def writeNull()(using Raise[WriteFailure]): Unit = sink(MNull)
  update def writeString(str: String)(using Raise[WriteFailure]): Unit = sink(MString(str))
  update def writeBoolean(b: Boolean)(using Raise[WriteFailure]): Unit = sink(MBool(b))
  update def writeInt(i: Int)(using Raise[WriteFailure]): Unit = sink(MInt(i))
  update def writeLong(l: Long)(using Raise[WriteFailure]): Unit = sink(MLong(l))
  update def writeDouble(d: Double)(using Raise[WriteFailure]): Unit = sink(MDouble(d))
  update def writeBigInt(b: BigInt)(using Raise[WriteFailure]): Unit = sink(MBigInt(b))
  update def writeBigDecimal(b: BigDecimal)(using Raise[WriteFailure]): Unit = sink(MBigDecimal(b))
  update def writeList()(using Raise[WriteFailure]): ListOutput^{any, this} = new InMemoryListOutput(sink)
  update def writeObject()(using Raise[WriteFailure]): ObjectOutput^{any, this} = new InMemoryObjectOutput(sink)

final class InMemoryListOutput(sink: MValue => Unit) extends ListOutput:
  private val buffer = Vector.newBuilder[MValue]
  update def writeElement(write: Output^ => Unit): Unit = write(new InMemoryOutput(v => buffer += v))
  update def finish(): Unit = sink(MList(buffer.result()))

final class InMemoryObjectOutput(sink: MValue => Unit) extends ObjectOutput:
  private val buffer = Vector.newBuilder[(String, MValue)]
  update def writeField(key: String)(write: Output^ => Unit)(using Raise[WriteFailure]): Unit =
    write(new InMemoryOutput(v => buffer += (key -> v)))
  update def finish(): Unit = sink(MObj(buffer.result()))

class InMemoryInput(value: MValue) extends InputAndSimpleInput:
  private def mismatch(expected: String): Nothing =
    raise(ReadFailure(s"expected $expected but got ${value.toString}"))

  update def readNull()(using Raise[ReadFailure]): Boolean = value == MNull
  update def readString()(using Raise[ReadFailure]): String = value match
    case MString(s) => s
    case _ => mismatch("string")
  update def readBoolean()(using Raise[ReadFailure]): Boolean = value match
    case MBool(b) => b
    case _ => mismatch("boolean")
  update def readInt()(using Raise[ReadFailure]): Int = value match
    case MInt(i) => i
    case _ => mismatch("int")
  update def readLong()(using Raise[ReadFailure]): Long = value match
    case MLong(l) => l
    case MInt(i) => i.toLong
    case _ => mismatch("long")
  update def readDouble()(using Raise[ReadFailure]): Double = value match
    case MDouble(d) => d
    case _ => mismatch("double")
  update def readBigInt()(using Raise[ReadFailure]): BigInt = value match
    case MBigInt(b) => b
    case _ => mismatch("bigint")
  update def readBigDecimal()(using Raise[ReadFailure]): BigDecimal = value match
    case MBigDecimal(b) => b
    case _ => mismatch("bigdecimal")
  update def readList()(using Raise[ReadFailure]): ListInput^{any, this} = value match
    case MList(items) => new InMemoryListInput(items)
    case _ => mismatch("list")
  update def readObject()(using Raise[ReadFailure]): ObjectInput^{any, this} = value match
    case MObj(fields) => new InMemoryObjectInput(fields)
    case _ => mismatch("object")
  update def skip()(using Raise[ReadFailure]): Unit = ()
  update def peekKind()(using Raise[ReadFailure]): InputKind = value match
    case MNull => InputKind.Null
    case MString(_) => InputKind.String
    case MBool(_) => InputKind.Boolean
    case MInt(_) | MLong(_) | MDouble(_) | MBigInt(_) | MBigDecimal(_) => InputKind.Number
    case MList(_) => InputKind.List
    case MObj(_) => InputKind.Object

final class InMemoryListInput(items: Vector[MValue]) extends ListInput:
  private var idx = 0
  update def hasNext(using Raise[ReadFailure]): Boolean = idx < items.length
  update def withElement[R](f: Input^ => R)(using Raise[ReadFailure]): R =
    val v = items(idx)
    idx += 1
    f(new InMemoryInput(v))

final class InMemoryFieldInput(val fieldName: String, value: MValue) extends InMemoryInput(value), FieldInput

final class InMemoryObjectInput(fields: Vector[(String, MValue)]) extends ObjectInput:
  private var idx = 0
  update def hasNext(using Raise[ReadFailure]): Boolean = idx < fields.length
  update def withField[R](f: FieldInput^ => R)(using Raise[ReadFailure]): R =
    val (name, v) = fields(idx)
    idx += 1
    f(new InMemoryFieldInput(name, v))

  // Finds the field wherever it is, like the old fixture did; the shuffled-order tests rely on it
  override update def withNamedField[R](name: String)(f: FieldInput^ => R)(using Raise[ReadFailure]): R =
    fields.find(_._1 == name) match
      case Some((found, v)) => f(new InMemoryFieldInput(found, v))
      case None => raise(ReadFailure(s"missing field: $name"))

trait Backend:
  type Repr
  def encode(write: Output^ => Unit): Repr
  def input(repr: Repr): Input^

object InMemoryBackend extends Backend:
  type Repr = MValue
  def encode(write: Output^ => Unit): Repr =
    var captured: MValue = MNull
    write(new InMemoryOutput(v => captured = v))
    captured
  def input(repr: Repr): Input^ = new InMemoryInput(repr)

// JSON declareSize is a no-op; this fixture captures declared sizes so exact element counts are observable.
final class RecordingOutput(sink: MValue => Unit, record: Int => Unit) extends OutputAndSimpleOutput:
  update def writeNull()(using Raise[WriteFailure]): Unit = sink(MNull)
  update def writeString(str: String)(using Raise[WriteFailure]): Unit = sink(MString(str))
  update def writeBoolean(b: Boolean)(using Raise[WriteFailure]): Unit = sink(MBool(b))
  update def writeInt(i: Int)(using Raise[WriteFailure]): Unit = sink(MInt(i))
  update def writeLong(l: Long)(using Raise[WriteFailure]): Unit = sink(MLong(l))
  update def writeDouble(d: Double)(using Raise[WriteFailure]): Unit = sink(MDouble(d))
  update def writeBigInt(b: BigInt)(using Raise[WriteFailure]): Unit = sink(MBigInt(b))
  update def writeBigDecimal(b: BigDecimal)(using Raise[WriteFailure]): Unit = sink(MBigDecimal(b))
  update def writeList()(using Raise[WriteFailure]): ListOutput^{any, this} = new RecordingListOutput(sink, record)
  update def writeObject()(using Raise[WriteFailure]): ObjectOutput^{any, this} = new RecordingObjectOutput(sink, record)

final class RecordingListOutput(sink: MValue => Unit, record: Int => Unit) extends ListOutput:
  private val buffer = Vector.newBuilder[MValue]
  override update def declareSize(size: Int): Unit = record(size)
  override def wantsDeclaredSize: Boolean = true
  update def writeElement(write: Output^ => Unit): Unit = write(new RecordingOutput(v => buffer += v, record))
  update def finish(): Unit = sink(MList(buffer.result()))

final class RecordingObjectOutput(sink: MValue => Unit, record: Int => Unit) extends ObjectOutput:
  private val buffer = Vector.newBuilder[(String, MValue)]
  override update def declareSize(size: Int): Unit = record(size)
  override def wantsDeclaredSize: Boolean = true
  update def writeField(key: String)(write: Output^ => Unit)(using Raise[WriteFailure]): Unit =
    write(new RecordingOutput(v => buffer += (key -> v), record))
  update def finish(): Unit = sink(MObj(buffer.result()))

object RecordingBackend extends Backend:
  type Repr = MValue
  def encode(write: Output^ => Unit): Repr =
    var captured: MValue = MNull
    write(new RecordingOutput(v => captured = v, _ => ()))
    captured
  def input(repr: Repr): Input^ = new InMemoryInput(repr)

  /** Encode `value`, returning the encoded value and the declared sizes in write order. */
  def declaredSizes[T: MCodec](value: T): (MValue, List[Int]) =
    var captured: MValue = MNull
    val sizes = List.newBuilder[Int]
    MCodec.write(new RecordingOutput(v => captured = v, n => sizes += n), value)
    (captured, sizes.result())
