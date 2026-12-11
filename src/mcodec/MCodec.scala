package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import halotukozak.made.*
import halotukozak.commons.raise.*

trait MCodec[T]:
  self: MCodec[T]^ =>

  def read(input: Input^)(using Raise[ReadFailure]): T

  def write(output: Output^, value: T)(using Raise[WriteFailure]): Unit

  /**
   * Maps the value in both directions. `onRead` may reject a value with `raise(ReadFailure("..."))` or `ensure`; a
   * non-fatal exception thrown by either function becomes a [[ReadFailure]] or a [[WriteFailure]].
   */
  final def transformed[U](onRead: T => Raise[ReadFailure] ?=> U)(onWrite: U => T): MCodec[U]^{this, onRead, onWrite} =
    new:
      def read(input: Input^)(using Raise[ReadFailure]): U =
        // Outside the `try`: a raise from `self.read` must not be taken for a failure of `onRead`
        val t = self.read(input)
        try onRead(t)
        catch
          // A raise from `onRead` is not a conversion failure. `boundary.Break` is not a `ControlThrowable`, so
          // `NonFatal` would take it for one
          case failure: ReadFailure => raise(failure)
          case break: scala.util.boundary.Break[?] => throw break
          case scala.util.control.NonFatal(e) => raise(ReadFailure("onRead conversion failed", e))
      def write(output: Output^, value: U)(using Raise[WriteFailure]): Unit =
        val t = try onWrite(value)
        catch case scala.util.control.NonFatal(e) => raise(WriteFailure("onWrite conversion failed", e))
        self.write(output, t)

  final def nullable: MCodec[T | Null]^{this} = new:
    def read(input: Input^)(using Raise[ReadFailure]): T | Null =
      if input.readNull() then null else self.read(input)
    def write(output: Output^, value: T | Null)(using Raise[WriteFailure]): Unit = value match
      case null => output.writeNull()
      case v => self.write(output, v)

object MCodec extends StdCodecs, ManualCodecs, JavaCodecs, Derivation, BsonCodecs:
  inline def apply[T: MCodec as c]: MCodec[T] = c

  inline def derived[T](using m: Made.Of[T]): MCodec[T] = deriveDispatch[T](m)

  def read[T: MCodec as codec](input: Input^)(using Raise[ReadFailure]): T = codec.read(input)
  def write[T: MCodec as codec](output: Output^, value: T)(using Raise[WriteFailure]): Unit = codec.write(output, value)

  def makeLazy[T](codec: => MCodec[T]^): MCodec[T]^{codec} = new:
    private lazy val c = codec
    def read(input: Input^)(using Raise[ReadFailure]): T = c.read(input)
    def write(output: Output^, value: T)(using Raise[WriteFailure]): Unit = c.write(output, value)
