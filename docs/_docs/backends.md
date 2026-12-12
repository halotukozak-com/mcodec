---
title: Backends
order: 4
---

# Backends

An `MCodec[T]` never names a format. It reads from an abstract
[`Input`](https://github.com/halotukozak-com/mcodec/blob/main/src/mcodec/Input.scala) and writes to an abstract
[`Output`](https://github.com/halotukozak-com/mcodec/blob/main/src/mcodec/Output.scala), a small streaming API. A
*backend* implements that pair for one wire format, and every derived codec runs against it unchanged.

## The `Input` / `Output` model

`Output` offers these ways to write:

- `writeNull()`
- a scalar, directly: `writeString` / `writeInt` / `writeLong` / `writeDouble` / `writeBoolean` / `writeBigInt` /
  `writeBigDecimal` (`writeByte`, `writeChar`, `writeBinary`, … sit on top of those)
- `writeList(): ListOutput` and `writeObject(): ObjectOutput`, sequential writers you feed elements or named fields

`Input` mirrors it: `readNull()`, the scalar reads (`readString()`, `readInt()`, …), `readList()`, `readObject()`, `skip()`, and `peekKind()`, which
probes the next value's kind without consuming it and is used by `@flatten` and `@outOfOrder`.

Every reader refuses input nested more than 256 levels deep (lists, objects and, in CBOR, tags) with a `ReadFailure`, so
untrusted data cannot exhaust the stack.

A `BigInt` or `BigDecimal` is read only up to 10000 characters and a decimal exponent of ±10000; anything larger is a
`ReadFailure`.

The scalar methods sit in `SimpleInput` and `SimpleOutput`, which `Input` and `Output` extend. `SimpleCodec` takes the
narrow types, so a scalar codec cannot reach for `readList()` by mistake.

A product codec calls `output.writeObject()`, writes each field by name, and closes it. A collection codec calls
`writeList()`. Reading walks `ObjectInput` / `ListInput` with `hasNext`, `withField`, and `withElement`; writing uses `writeField` and
`writeElement`. Each hands the field or element to a callback, so it cannot be kept past its step. Every read method takes a
`Raise[ReadFailure]`, so a malformed input is a raised failure and not an exception.

## The JSON backend

`Json.write[T](value)` and `Json.read[T](string)` each need a `given MCodec[T]`. Reading takes a `Raise[ReadFailure]` and
writing a `Raise[WriteFailure]`, both from [commons](https://github.com/halotukozak-com/commons): a failure is raised
into the enclosing scope, and the caller picks the shape of the result with `either`, `option` or `maybe`:

```scala
import halotukozak.mcodec.*
import halotukozak.commons.raise.*

case class Point(x: Int, y: Int) derives MCodec

val s: Either[WriteFailure, String] = either(Json.write(Point(1, 2))) // Right({"x":1,"y":2})
val p: Either[ReadFailure, Point] = either(Json.read[Point]("""{"x":1,"y":2}"""))
val bad: Option[Point] = option(Json.read[Point]("not json"))
```

`Json.writePretty(value, indent = 2)` indents the output with `indent` spaces per level. `Json.readFrom(reader)` and
`Json.writeTo(value, writer)` take a `java.io.Reader` and `java.io.Writer`; both buffer the whole text, so they are
conveniences, not incremental streaming.

`Json.write` builds the `String` through a `JsonOutput`. `Json.read` parses it with a `JsonReader` behind a
`JsonInput` and checks that nothing is left over.

## BSON and CBOR

`Bson` and `Cbor` work the same way, over `Array[Byte]`:

```scala
import halotukozak.mcodec.*
import halotukozak.commons.raise.*

case class Point(x: Int, y: Int) derives MCodec

val p: Either[ReadFailure | WriteFailure, Point] =
  either[ReadFailure | WriteFailure, Point](Cbor.read[Point](Cbor.write(Point(1, 2))))
```

`Json`, `Cbor` and `Bson` all extend `Format[Repr]`, which is just `read[T: MCodec](repr: Repr)(using Raise[ReadFailure]): T` and
`write[T: MCodec](value: T)(using Raise[WriteFailure]): Repr`, so code that is generic over the wire format can take a `Format[?]`.

BSON has no bare top-level scalar or array, so `Bson.write` needs a `T` that encodes as an object and raises a
`WriteFailure` otherwise. Both `read` methods check that nothing is left over.

## Writing your own backend

Implement `Input` and `Output`. The `Input` / `Output` helper traits fold the simple
readers and writers in when your format doesn't split them out. Every existing `MCodec[T]` then works against your
backend as is.
