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

`Output` offers three things to write:

- `writeNull()`
- `writeSimple(): SimpleOutput`, then one of `writeString` / `writeInt` / `writeLong` / `writeDouble` /
  `writeBoolean` / `writeBigInt` / `writeBigDecimal` (`writeByte`, `writeChar`, `writeBinary`, … sit on top of those)
- `writeList(): ListOutput` and `writeObject(): ObjectOutput`, sequential writers you feed elements or named fields

`Input` mirrors it: `readNull()`, `readSimple()`, `readList()`, `readObject()`, `skip()`, and `peekKind()`, which
probes the next value's kind without consuming it and is used by `@flatten` and `@outOfOrder`.

A product codec calls `output.writeObject()`, writes each field by name, and closes it. A collection codec calls
`writeList()`. Reading walks `ObjectInput` / `ListInput` with `hasNext`, `nextField()`, and `nextElement()`. Every read method takes a
`Raise[ReadFailure]`, so a malformed input is a raised failure and not an exception.

## The JSON backend

`Json.write[T](value)` and `Json.read[T](string)` each need a `given MCodec[T]`:

```scala
import halotukozak.mcodec.*

case class Point(x: Int, y: Int) derives MCodec

val s: String = Json.write(Point(1, 2)) // {"x":1,"y":2}
val p: Point = Json.read[Point](s)
```

Every format also has `readOrRaise`, which raises a `ReadFailure` into the enclosing
[`Raise`](https://github.com/halotukozak-com/commons) scope instead of throwing it. The caller picks the shape of the
result with `either`, `option` or `maybe`:

```scala
import halotukozak.mcodec.*
import halotukozak.commons.raise.*

case class Point(x: Int, y: Int) derives MCodec

val parsed: Either[ReadFailure, Point] = either(Json.readOrRaise[Point]("""{"x":1,"y":2}"""))
val maybePoint: Option[Point] = option(Json.readOrRaise[Point]("not json"))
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

case class Point(x: Int, y: Int) derives MCodec

val bytes: Array[Byte] = Cbor.write(Point(1, 2))
val p: Point = Cbor.read[Point](bytes)
```

`Json`, `Cbor` and `Bson` all extend `Format[Repr]`, which is just `read[T: MCodec](repr: Repr): T` and
`write[T: MCodec](value: T): Repr`, so code that is generic over the wire format can take a `Format[?]`.

BSON has no bare top-level scalar or array, so `Bson.write` needs a `T` that encodes as an object and throws a
`WriteFailure` otherwise. Both `read` methods check that nothing is left over.

## Writing your own backend

Implement `Input` and `Output`. The `InputAndSimpleInput` / `OutputAndSimpleOutput` helper traits fold the simple
readers and writers in when your format doesn't split them out. Every existing `MCodec[T]` then works against your
backend as is.
