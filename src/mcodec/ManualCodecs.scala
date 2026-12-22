package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import scala.reflect.ClassTag
import halotukozak.commons.{?:, Maybe}
import halotukozak.commons.raise.*

trait ManualCodecs:
  def fromKeyCodec[T](using kc: MKeyCodec[T]): MCodec[T] = new SimpleCodec[T]:
    def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): T = kc.readKey(in.readString())
    def writeSimple(out: SimpleOutput^, v: T)(using Raise[WriteFailure]): Unit = out.writeString(kc.writeKey(v))

  def subclassCodec[T, S](
    narrow: S => Maybe[T],
    widen: T => S,
  )(using parent: MCodec[S]^,
  ): MCodec[T]^{narrow, widen, parent} = new:
    def read(input: Input^)(using Raise[ReadFailure]): T =
      narrow(parent.read(input)) ?: raise(ReadFailure("value is not the expected subclass"))
    def write(output: Output^, value: T)(using Raise[WriteFailure]): Unit = parent.write(output, widen(value))

  def subclassCodec[T <: S: ClassTag, S](using parent: MCodec[S]^): MCodec[T]^{parent} = new:
    def read(input: Input^)(using Raise[ReadFailure]): T = parent.read(input) match
      case t: T => t
      case other =>
        raise(
          ReadFailure(
            s"${String.valueOf(other)} is not an instance of ${summon[ClassTag[T]].runtimeClass.getName}",
          ),
        )
    def write(output: Output^, value: T)(using Raise[WriteFailure]): Unit = parent.write(output, value)
