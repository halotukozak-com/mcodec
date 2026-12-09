package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import halotukozak.commons.raise.*

/** A wire format that reads and writes whole values of any type that has an [[MCodec]]. */
trait Format[Repr]:
  def read[T: MCodec](repr: Repr): T
  def write[T: MCodec](value: T): Repr

  /**
   * Like [[read]], but a failure is raised into the enclosing scope instead of thrown, so the caller picks the shape of
   * the result: `either(Json.readOrRaise[T](s))`, `option(...)`, or `maybe(...)`.
   */
  def readOrRaise[T: MCodec](repr: Repr)(using Raise[ReadFailure]): T =
    try read[T](repr)
    catch case failure: ReadFailure => raise(failure)
