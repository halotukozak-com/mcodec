# Capture checking

Capture checking is switched on per file, with

```scala
import language.experimental.captureChecking
```

right after the `package` clause, in sources and tests alike (`src`, `src-jvm`, `test/src`, `test/src-jvm`; the
benchmark module is not part of the library and is left as it is). There is no global
`-language:experimental.captureChecking` flag: a file that cannot be checked yet stays out, with a comment at its
top saying why, and is listed below.

Separation checking is switched on the same way, with `import language.experimental.separationChecking` next to it
(Scala 3.9.0 needs both). It is off in the files listed under
[Files with capture checking but without separation checking](#files-with-capture-checking-but-without-separation-checking);
every other file with capture checking has it on.

Checked with Scala 3.9.0 on the JVM. Every file not listed here has capture checking on.

## Files without capture checking

### Sources

| File | Reason |
|------|--------|
| `src/mcodec/MCodec.scala` | [Codecs that capture functions](#codecs-that-capture-functions) |
| `src/mcodec/MKeyCodec.scala` | [Codecs that capture functions](#codecs-that-capture-functions) |
| `src/mcodec/ManualCodecs.scala` | [Codecs that capture functions](#codecs-that-capture-functions) |
| `src/mcodec/DerivedCodecs.scala` | [Codecs that capture functions](#codecs-that-capture-functions) |
| `src/mcodec/Input.scala` | [Inputs and outputs that return `this`](#inputs-and-outputs-that-return-this) |
| `src/mcodec/Output.scala` | [Inputs and outputs that return `this`](#inputs-and-outputs-that-return-this) |
| `src/mcodec/Derivation.scala` | [Derivation does not type](#derivation-does-not-type) |

### Tests

| File | Reason |
|------|--------|
| `test/src/mcodec/InMemory.scala` | [Inputs and outputs that return `this`](#inputs-and-outputs-that-return-this) |
| `test/src/mcodec/AdtDerivationTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/AdtWireShapeTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/BsonFormatTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/CustomOptionalFieldTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/DefaultCaseTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/DefaultsReadTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/DerivationCacheTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/DerivationTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/ErrorMessageTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/FailureParityTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/FieldPathTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/FlatDiscriminatorTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/GeneratedMemberTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/NameAnnotTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/NullableFieldOmitTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/OptionFieldOmitTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/OptionalParamTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/OutOfOrderTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/RecursiveDerivationTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/SizedCodecTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/SubclassCodecTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/TransientDefaultTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/TypedFailureReadTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/TypedFailureTest.scala` | [Derivation does not type](#derivation-does-not-type) |
| `test/src/mcodec/WireParityTest.scala` | [Derivation does not type](#derivation-does-not-type) |

## Files with capture checking but without separation checking

| File | Reason |
|------|--------|
| `src/mcodec/BsonCodecs.scala` | [`ObjectId` over an `Array[Byte]`](#objectid-over-an-arraybyte) |
| `src/mcodec/BsonInput.scala` | [Mutable variables in classes that are not `Stateful`](#mutable-variables-in-classes-that-are-not-stateful) |
| `src/mcodec/BsonOutput.scala` | [`Array` does not conform to a plain `Array`](#array-does-not-conform-to-a-plain-array) |
| `src/mcodec/BsonTypes.scala` | [`ObjectId` over an `Array[Byte]`](#objectid-over-an-arraybyte) |
| `src/mcodec/CborInput.scala` | [Mutable variables in classes that are not `Stateful`](#mutable-variables-in-classes-that-are-not-stateful) |
| `src/mcodec/CborOutput.scala` | [Mutable variables in classes that are not `Stateful`](#mutable-variables-in-classes-that-are-not-stateful) |
| `src/mcodec/DerivedCodecs.scala` | [`Array` does not conform to a plain `Array`](#array-does-not-conform-to-a-plain-array) |
| `src/mcodec/Input.scala` | [Mutable variables in classes that are not `Stateful`](#mutable-variables-in-classes-that-are-not-stateful) |
| `src/mcodec/JsonInput.scala` | [Mutable variables in classes that are not `Stateful`](#mutable-variables-in-classes-that-are-not-stateful) |
| `src/mcodec/JsonOutput.scala` | [Mutable variables in classes that are not `Stateful`](#mutable-variables-in-classes-that-are-not-stateful) |
| `src/mcodec/ManualCodecs.scala` | [Hidden capabilities](#hidden-capabilities) |
| `src/mcodec/Marker.scala` | [Hidden capabilities](#hidden-capabilities) |
| `src/mcodec/Output.scala` | [Mutable variables in classes that are not `Stateful`](#mutable-variables-in-classes-that-are-not-stateful) |
| `src/mcodec/Replay.scala` | [Mutable variables in classes that are not `Stateful`](#mutable-variables-in-classes-that-are-not-stateful) |
| `src/mcodec/StdCodecs.scala` | [`Array` does not conform to a plain `Array`](#array-does-not-conform-to-a-plain-array) |
| `test/src-jvm/mcodec/IoContractExtJvmOnlyTest.scala` | [Hidden capabilities](#hidden-capabilities) |
| `test/src-jvm/mcodec/JavaEnumCodecTest.scala` | [Hidden capabilities](#hidden-capabilities) |
| `test/src/mcodec/BsonBackend.scala` | [`Array` does not conform to a plain `Array`](#array-does-not-conform-to-a-plain-array) |
| `test/src/mcodec/BsonConv.scala` | [Hidden capabilities](#hidden-capabilities) |
| `test/src/mcodec/BsonRoundTripTest.scala` | [`ObjectId` over an `Array[Byte]`](#objectid-over-an-arraybyte) |
| `test/src/mcodec/CborBackend.scala` | [`Array` does not conform to a plain `Array`](#array-does-not-conform-to-a-plain-array) |
| `test/src/mcodec/CborConv.scala` | [`Array` does not conform to a plain `Array`](#array-does-not-conform-to-a-plain-array) |
| `test/src/mcodec/CborFormatTest.scala` | [`Array` does not conform to a plain `Array`](#array-does-not-conform-to-a-plain-array) |
| `test/src/mcodec/EnumStringTest.scala` | [`Array` does not conform to a plain `Array`](#array-does-not-conform-to-a-plain-array) |
| `test/src/mcodec/ExtendedStdCodecsTest.scala` | [`Array` does not conform to a plain `Array`](#array-does-not-conform-to-a-plain-array) |
| `test/src/mcodec/ForSealedEnumTest.scala` | [`Array` does not conform to a plain `Array`](#array-does-not-conform-to-a-plain-array) |
| `test/src/mcodec/InMemory.scala` | [Mutable variables in classes that are not `Stateful`](#mutable-variables-in-classes-that-are-not-stateful) |
| `test/src/mcodec/IoContractExtTest.scala` | [Hidden capabilities](#hidden-capabilities) |
| `test/src/mcodec/IoContractTest.scala` | [Hidden capabilities](#hidden-capabilities) |
| `test/src/mcodec/JavaHashSetIntTest.scala` | [Hidden capabilities](#hidden-capabilities) |
| `test/src/mcodec/ManualApiTest.scala` | [Hidden capabilities](#hidden-capabilities) |
| `test/src/mcodec/RoundTrip.scala` | [Hidden capabilities](#hidden-capabilities) |
| `test/src/mcodec/StdCodecsTest.scala` | [`Array` does not conform to a plain `Array`](#array-does-not-conform-to-a-plain-array) |

## Reasons

### Codecs that capture functions

`MCodec.transformed`, `MKeyCodec.create`, `ManualCodecs.createSimple` / `createList` / `createObject` return a new
codec that closes over the functions passed in, and the derived codec classes (`ProductCodec`, `NestedSumCodec`,
...) keep their child codecs and functions in fields. Under capture checking the declared result types
(`MCodec[U]`, `MKeyCodec[K]`, and the pure base traits such as `ObjectCodec`) admit no captures:

```
Found:    MCodec[U]^{onRead, MCodec.this, onWrite}
Required: MCodec[U]
Note that capability `onRead` cannot flow into capture set {}.
```

Checking these files means stating the captures in the API, such as `MCodec[U]^{onRead, onWrite}`, or declaring
the codec traits as capabilities. Both change public signatures, so they are left for a separate change.

### Inputs and outputs that return `this`

`InputAndSimpleInput.readSimple()` and `OutputAndSimpleOutput.writeSimple()` return `this`, whose type is
`InputAndSimpleInput^{any}`, as a pure `SimpleInput` / `SimpleOutput`. The in-memory test outputs hit the same
wall: they hold a `sink` function and are returned as a pure `ListOutput` / `ObjectOutput`.

```
Found:    (InputAndSimpleInput.this : InputAndSimpleInput^{any})
Required: SimpleInput
Note that capability `any` cannot flow into capture set {}.
```

### Derivation does not type

`MCodec` derivation does not type in a capture-checked file. The tuple types it builds carry capture-set
variables, and `Tuple.Map` (and the commons `containsOnly.Loop` evidence in `Derivation.scala`) cannot reduce on them:

```
enum Shape derives MCodec:
                   ^
Found:    (x10 : ((Boolean *: EmptyTuple.type^{EmptyTuple})^{} *: ...)^{} @RuntimeChecked)
Required: Tuple.Map[...]
```

So every test file that derives a codec stays out, and so would any user file that does. This is the same compiler
limitation as in commons and made (halotukozak-com/commons#103, halotukozak-com/made#208). `Derivation.scala` also
uses an inline summon fallback (`case given MCodec[head] => ...`) that no longer types.

### Mutable variables in classes that are not `Stateful`

`private var pos = 0` in a reader or writer class fails with `Mutable variable pos is defined in a class that does not
extend Stateful or Mutable. The variable needs to be annotated with untrackedCaptures to allow this.` Making the cursor
classes `caps.Mutable` (or annotating each `var`) would fix it, but changes the classes' public capture behaviour, so it
is left for a separate change.

### `Array` does not conform to a plain `Array`

With separation checking an `Array[T]` value has the type `Array[T]^{any.rd}`, and it no longer conforms to `Array[T]` or
`Array[T]^{}` where the code, a library signature (`new String(bytes, ...)`, scalacheck's `Buildable`) or a codec
(`MCodec[Array[Int]]`) asks for one. Writing to an array held read-only fails too (`Cannot call update method update`).

### `ObjectId` over an `Array[Byte]`

`ObjectId` is a value class over `Array[Byte]`; `ObjectId.this.bytes` cannot flow into the capture set `{}` that a plain
`ObjectId` has, so every file that uses `ObjectId` is affected, `BsonCodecs.scala` included.

### Hidden capabilities

`Separation failure`: an argument, a returned `this` (`readSimple(): SimpleInput = this`) or an inferred tuple such as
`(Output^, () => MValue^{})` hides capabilities that another part of the same value captures, so the two parts overlap.
