---
title: Combinators
order: 3
---

# Combinators

Some types already map onto a representation with a codec: a newtype over `String`, an `opaque type`, a value that is
really an `Int`. Build their `MCodec` from that one instead of deriving.

## `transformed` — map an existing codec

`transformed` turns an `MCodec[T]` into an `MCodec[U]` given both directions of the conversion. The arguments are
read-first and curried. A `NonFatal` throw from `onRead` surfaces as a `ReadFailure`, from `onWrite` as a
`WriteFailure`, so it also suits conversions that can fail, such as parsing or validation:

```scala
import halotukozak.mcodec.*

opaque type Email = String
given MCodec[Email] = MCodec[String].transformed[Email](identity)(identity)

case class UserId(value: Int)
given MCodec[UserId] = MCodec[Int].transformed(UserId(_))(_.value)
```

## `nullable` — allow an explicit `null`

mcodec compiles with `-Yexplicit-nulls`, so nullability shows in the types. `nullable` widens `MCodec[T]` to
`MCodec[T | Null]`. It writes `null` for the null case and reads a JSON `null` back to it:

```scala
import halotukozak.mcodec.*

val nullableInt: MCodec[Int | Null] = MCodec[Int].nullable

given MCodec[String | Null] = MCodec[String].nullable
```

## `makeLazy` — break a derivation cycle

`MCodec.makeLazy` holds off on the wrapped codec until first use. `derives MCodec` already ties the knot for
self-referential types, so this is only for cycles you wire by hand:

```scala
import halotukozak.mcodec.*

final case class Expr(sub: Option[Expr])

given exprCodec: MCodec[Expr] = MCodec.makeLazy(MCodec.derived[Expr])
```

## Writing a codec by hand

Implement `MCodec` against the raw `Input` / `Output`:

```scala
import halotukozak.mcodec.*

final case class Wrap(n: Int)

given MCodec[Wrap]:
  def read(in: Input): Wrap = Wrap(MCodec.read[Int](in))
  def write(out: Output, w: Wrap): Unit = MCodec.write(out, w.n)
```

In a file with capture checking turned on, the parameters are `Input^` and `Output^`.

For common shapes there are base traits that handle `null` and the shape check for you: `SimpleCodec` (one scalar via
`in.readInt()` / `out.writeInt(…)`), `ListCodec`, and `ObjectCodec`. They let you drive the streaming API without
routing through another `MCodec`.

## `forceTransientDefaults`

Wraps a codec so it writes every [`@transientDefault`](annotations.html) field even when it matches the default,
recursing into nested products. Reads are unaffected.

```scala
import halotukozak.mcodec.*
import halotukozak.mcodec.annotation.transientDefault

case class Config(@transientDefault verbose: Boolean = false, name: String) derives MCodec

val verbose = MCodec.forceTransientDefaults(MCodec[Config])
```
