package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import halotukozak.commons.raise.*

/** A wire format that reads and writes whole values of any type that has an [[MCodec]]. */
trait Format[Repr]:
  /** Reads a `T`, raising a [[ReadFailure]] into the enclosing scope: `either(Json.readOrRaise[T](s))`. */
  def readOrRaise[T: MCodec](repr: Repr)(using Raise[ReadFailure]): T

  /** Reads a `T`, throwing the [[ReadFailure]] if there is one. */
  def read[T: MCodec](repr: Repr): T

  /** Writes a `T`, raising a [[WriteFailure]] into the enclosing scope. */
  def writeOrRaise[T: MCodec](value: T)(using Raise[WriteFailure]): Repr

  /** Writes a `T`, throwing the [[WriteFailure]] if there is one. */
  def write[T: MCodec](value: T): Repr

/**
 * Runs `block` and throws the failure it raises. A plain function and not a method of [[Format]]: the Scala.js
 * optimizer mis-dispatches a shared implementation when `Repr` is a `String` for one format and a byte array for another.
 */
inline private[mcodec] def throwing[T](inline block: Raise[ReadFailure] ?=> T): T =
  either[ReadFailure, T](block) match
    case Right(value) => value
    case Left(failure) => throw failure

/** [[throwing]] for the write side. */
inline private[mcodec] def throwingWrite[T](inline block: Raise[WriteFailure] ?=> T): T =
  either[WriteFailure, T](block) match
    case Right(value) => value
    case Left(failure) => throw failure
