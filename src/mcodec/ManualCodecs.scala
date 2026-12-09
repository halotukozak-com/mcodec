package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import scala.reflect.ClassTag

trait ManualCodecs:
  def fromKeyCodec[T](using kc: MKeyCodec[T]): MCodec[T] = new SimpleCodec[T]:
    def readSimple(in: SimpleInput^): T = kc.readKey(in.readString())
    def writeSimple(out: SimpleOutput^, v: T): Unit = out.writeString(kc.writeKey(v))

  def subclassCodec[T, S](
    narrow: S => Option[T],
    widen: T => S,
  )(using parent: MCodec[S]^,
  ): MCodec[T]^{narrow, widen, parent} = new:
    def read(input: Input^): T =
      narrow(parent.read(input)).getOrElse(throw ReadFailure("value is not the expected subclass"))
    def write(output: Output^, value: T): Unit = parent.write(output, widen(value))

  def subclassCodec[T <: S: ClassTag, S](using parent: MCodec[S]^): MCodec[T]^{parent} = new:
    def read(input: Input^): T = parent.read(input) match
      case t: T => t
      case other =>
        throw ReadFailure(
          s"${String.valueOf(other)} is not an instance of ${summon[ClassTag[T]].runtimeClass.getName}",
        )
    def write(output: Output^, value: T): Unit = parent.write(output, value)
