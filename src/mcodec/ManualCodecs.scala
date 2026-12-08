package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import scala.reflect.ClassTag

trait ManualCodecs:
  def createSimple[T](r: SimpleInput^ => T, w: (SimpleOutput^, T) => Unit): MCodec[T]^{r, w} = new SimpleCodec[T]:
    def readSimple(in: SimpleInput^): T = r(in)
    def writeSimple(out: SimpleOutput^, v: T): Unit = w(out, v)

  def createList[T](r: ListInput^ => T, w: (ListOutput^, T) => Unit): MCodec[T]^{r, w} = new ListCodec[T]:
    def readList(in: ListInput^): T = r(in)
    def writeList(out: ListOutput^, v: T): Unit = w(out, v)

  def createObject[T](r: ObjectInput^ => T, w: (ObjectOutput^, T) => Unit): MCodec[T]^{r, w} = new ObjectCodec[T]:
    def readObject(in: ObjectInput^): T = r(in)
    def writeObject(out: ObjectOutput^, v: T): Unit = w(out, v)

  def nonNullString[T](r: String => T, w: T => String): MCodec[T]^{r, w} =
    createSimple(in => r(in.readString()), (out, v) => out.writeString(w(v)))

  def fromKeyCodec[T](using kc: MKeyCodec[T]): MCodec[T] = nonNullString(kc.readKey, kc.writeKey)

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
