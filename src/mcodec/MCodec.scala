package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import halotukozak.commons.raise.*
import halotukozak.made.*

trait MCodec[T]:
  self: MCodec[T]^ =>

  def read(input: Input^): T

  def write(output: Output^, value: T): Unit

  final def transformed[U](onRead: T => U)(onWrite: U => T): MCodec[U]^{this, onRead, onWrite} = new:
    def read(input: Input^): U =
      try onRead(self.read(input))
      catch case scala.util.control.NonFatal(e) => throw ReadFailure("onRead conversion failed", e)
    def write(output: Output^, value: U): Unit =
      val t = try onWrite(value)
      catch case scala.util.control.NonFatal(e) => throw WriteFailure("onWrite conversion failed", e)
      self.write(output, t)

  /**
   * Like [[transformed]], but `onRead` reports an invalid value by raising a message (`raise("not an email")`,
   * `ensure(...)`) instead of throwing. The message becomes the [[ReadFailure]].
   */
  final def transformedOrRaise[U](onRead: Raise[String] ?=> T => U)(onWrite: U => T)
    : MCodec[U]^{this, onRead, onWrite} =
    new:
      def read(input: Input^): U =
        either[String, U](onRead(self.read(input))) match
          case Right(u) => u
          case Left(message) => throw ReadFailure(message)
      def write(output: Output^, value: U): Unit =
        val t = try onWrite(value)
        catch case scala.util.control.NonFatal(e) => throw WriteFailure("onWrite conversion failed", e)
        self.write(output, t)

  final def nullable: MCodec[T | Null]^{this} = new:
    def read(input: Input^): T | Null =
      if input.readNull() then null else self.read(input)
    def write(output: Output^, value: T | Null): Unit = value match
      case null => output.writeNull()
      case v => self.write(output, v)

object MCodec extends StdCodecs, ManualCodecs, JavaCodecs, Derivation, BsonCodecs:
  inline def apply[T: MCodec as c]: MCodec[T] = c

  inline def derived[T](using m: Made.Of[T]): MCodec[T] = deriveDispatch[T](m)

  def read[T: MCodec as codec](input: Input^): T = codec.read(input)
  def write[T: MCodec as codec](output: Output^, value: T): Unit = codec.write(output, value)

  def makeLazy[T](codec: => MCodec[T]^): MCodec[T]^{codec} = new:
    private lazy val c = codec
    def read(input: Input^): T = c.read(input)
    def write(output: Output^, value: T): Unit = c.write(output, value)
