package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking
import halotukozak.commons.raise.*

/**
 * Deepest nesting a reader accepts. Reading recurses once per level (a recursive codec, or a CBOR tag or container being
 * skipped), so untrusted input could otherwise exhaust the stack with a `StackOverflowError`, which no `Raise` can catch.
 */
private[mcodec] inline val MaxNestingDepth = 256

/** Counts how many lists, objects and tags a reader is currently inside. */
private[mcodec] trait NestingGuard extends caps.Mutable:
  private var depth = 0

  private[mcodec] update def enter()(using Raise[ReadFailure]): Unit =
    if depth >= MaxNestingDepth then raise(ReadFailure(s"nesting is deeper than $MaxNestingDepth levels"))
    depth += 1

  private[mcodec] update def leave(): Unit = depth -= 1
