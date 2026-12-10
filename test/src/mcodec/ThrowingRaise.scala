package halotukozak.mcodec

import halotukozak.commons.raise.Raise

// Test-only: lets a test call `codec.read(input)` directly and see the failure as an exception, which is what most
// tests assert. A test that wants the raised value wraps the call in `either(...)`, whose scope takes precedence.
given throwingRaise: Raise[ReadFailure]:
  def raise(failure: ReadFailure): Nothing = throw failure

given throwingWriteRaise: Raise[WriteFailure]:
  def raise(failure: WriteFailure): Nothing = throw failure
