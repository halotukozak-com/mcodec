package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

/** A wire format that reads and writes whole values of any type that has an [[MCodec]]. */
trait Format[Repr]:
  def read[T: MCodec](repr: Repr): T
  def write[T: MCodec](value: T): Repr
