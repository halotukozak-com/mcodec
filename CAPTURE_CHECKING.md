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

## Unchecked files

Every unchecked file has a note at its top that links the issues covering it. Each issue lists its files and says what has to happen.

| Issue | Cause | Files |
|---|---|---|
| [#180](https://github.com/halotukozak-com/mcodec/issues/180) | `Array` capture sets | 32 |
| [#181](https://github.com/halotukozak-com/mcodec/issues/181) | `ObjectId` wraps an `Array` | 1 |
| [#182](https://github.com/halotukozak-com/mcodec/issues/182) | compiler separation failures | 7 |
| [#183](https://github.com/halotukozak-com/mcodec/issues/183) | `Tuple.Map` does not reduce | 25 |
| [#184](https://github.com/halotukozak-com/mcodec/issues/184) | derivation fails with `Required: Nothing` | 1 |
| [#188](https://github.com/halotukozak-com/mcodec/issues/188) | wrappers fail under coverage instrumentation | 1 |

## Inputs and outputs

`Input`, `Output` and their parts are `caps.Stateful`: reading or writing is an `update` method, and codecs take them
with `^`. A nested value is returned as `^{any, this}`, a view with its own state that also reaches its parent. The
types do not stop a view from being used after the next one is taken
([#187](https://github.com/halotukozak-com/mcodec/issues/187)).
