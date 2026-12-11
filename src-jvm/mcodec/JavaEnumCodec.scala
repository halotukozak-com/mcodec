package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import java.lang as jl
import scala.reflect.{classTag, ClassTag}
import halotukozak.commons.raise.*

// Kept separate from JavaCodecs (and out of MCodec's mixin scope) because
// java.lang.Enum.valueOf(Class, String) has no Scala.js/Scala Native javalib
// implementation, so this given can only exist on the JVM. Still resolves the
// same way for JVM consumers: it's a top-level given in this package, so it's
// in implicit scope for anyone in the package or importing halotukozak.mcodec.*.

// The Class[E] cast is the standard reflect idiom for Java enum reflection, not a null cast.
given jEnumCodec: [E <: jl.Enum[E]: ClassTag] => SimpleCodec[E]:
  def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): E =
    jl.Enum.valueOf(classTag[E].runtimeClass.asInstanceOf[Class[E]], in.readString())
  def writeSimple(out: SimpleOutput^, v: E)(using Raise[WriteFailure]): Unit = out.writeString(v.name.nn)
