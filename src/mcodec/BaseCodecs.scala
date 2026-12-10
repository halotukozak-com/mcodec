package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking
import halotukozak.commons.raise.*

trait NullSafeCodec[T] extends MCodec[T]:
  def readNonNull(input: Input^)(using Raise[ReadFailure]): T
  def writeNonNull(output: Output^, value: T)(using Raise[WriteFailure]): Unit

  final def read(input: Input^)(using Raise[ReadFailure]): T =
    if input.readNull() then raise(ReadFailure("null is not allowed here"))
    else readNonNull(input)

  final def write(output: Output^, value: T)(using Raise[WriteFailure]): Unit = writeNonNull(output, value)

trait SimpleCodec[T] extends NullSafeCodec[T]:
  def readSimple(input: SimpleInput^)(using Raise[ReadFailure]): T
  def writeSimple(output: SimpleOutput^, value: T)(using Raise[WriteFailure]): Unit
  final def readNonNull(input: Input^)(using Raise[ReadFailure]): T = readSimple(input.readSimple())
  final def writeNonNull(output: Output^, value: T)(using Raise[WriteFailure]): Unit =
    writeSimple(output.writeSimple(), value)

trait ListCodec[T] extends NullSafeCodec[T]:
  def readList(input: ListInput^)(using Raise[ReadFailure]): T
  def writeList(output: ListOutput^, value: T)(using Raise[WriteFailure]): Unit
  final def readNonNull(input: Input^)(using Raise[ReadFailure]): T =
    val li = input.readList()
    val r = readList(li)
    li.skipRemaining()
    r
  final def writeNonNull(output: Output^, value: T)(using Raise[WriteFailure]): Unit =
    val lo = output.writeList()
    writeList(lo, value)
    lo.finish()

/** A codec able to report the exact number of elements/fields it will write for a value. */
trait SizedCodec[T]:
  def sizeOf(value: T): Int

trait ObjectCodec[T] extends NullSafeCodec[T]:
  def readObject(input: ObjectInput^)(using Raise[ReadFailure]): T
  def writeObject(output: ObjectOutput^, value: T)(using Raise[WriteFailure]): Unit
  final def readNonNull(input: Input^)(using Raise[ReadFailure]): T =
    val oi = input.readObject()
    val r = readObject(oi)
    oi.skipRemaining()
    r
  final def writeNonNull(output: Output^, value: T)(using Raise[WriteFailure]): Unit =
    val oo = output.writeObject()
    writeObject(oo, value)
    oo.finish()
