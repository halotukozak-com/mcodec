package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import halotukozak.commons.raise.*

/** A wire format that reads and writes whole values of any type that has an [[MCodec]]. */
trait Format[Repr]:
  /** Reads a `T`, raising a [[ReadFailure]] into the enclosing scope: `either(Json.read[T](s))`. */
  def read[T: MCodec](repr: Repr)(using Raise[ReadFailure]): T

  /** Writes a `T`, raising a [[WriteFailure]] into the enclosing scope: `either(Json.write(value))`. */
  def write[T: MCodec](value: T)(using Raise[WriteFailure]): Repr
