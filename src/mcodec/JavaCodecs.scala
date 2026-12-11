package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import java.lang as jl
import java.math as jm
import java.util as ju
import scala.jdk.CollectionConverters.*
import halotukozak.commons.raise.*

trait JavaCodecs:
  this: MCodec.type =>

  given jBooleanCodec: MCodec[jl.Boolean | Null] =
    booleanCodec.transformed[jl.Boolean](jl.Boolean.valueOf(_))(_.booleanValue).nullable
  given jCharacterCodec: MCodec[jl.Character | Null] =
    charCodec.transformed[jl.Character](jl.Character.valueOf(_))(_.charValue).nullable
  given jByteCodec: MCodec[jl.Byte | Null] =
    byteCodec.transformed[jl.Byte](jl.Byte.valueOf(_))(_.byteValue).nullable
  given jShortCodec: MCodec[jl.Short | Null] =
    shortCodec.transformed[jl.Short](jl.Short.valueOf(_))(_.shortValue).nullable
  given jIntegerCodec: MCodec[jl.Integer | Null] =
    intCodec.transformed[jl.Integer](jl.Integer.valueOf(_))(_.intValue).nullable
  given jLongCodec: MCodec[jl.Long | Null] =
    longCodec.transformed[jl.Long](jl.Long.valueOf(_))(_.longValue).nullable
  given jFloatCodec: MCodec[jl.Float | Null] =
    floatCodec.transformed[jl.Float](jl.Float.valueOf(_))(_.floatValue).nullable
  given jDoubleCodec: MCodec[jl.Double | Null] =
    doubleCodec.transformed[jl.Double](jl.Double.valueOf(_))(_.doubleValue).nullable
  given jBigIntegerCodec: MCodec[jm.BigInteger | Null] =
    bigIntCodec.transformed[jm.BigInteger](_.bigInteger)(BigInt(_)).nullable
  given jBigDecimalCodec: MCodec[jm.BigDecimal | Null] =
    bigDecimalCodec.transformed[jm.BigDecimal](_.bigDecimal)(BigDecimal(_)).nullable

  trait JFactory[A, C]:
    def newBuilder: JBuilder[A, C]

  trait JBuilder[A, C]:
    def add(a: A): Unit
    def result(): C

  given arrayListFactory: [A] => JFactory[A, ju.ArrayList[A]] = new:
    def newBuilder = new JBuilder[A, ju.ArrayList[A]]:
      private val c = new ju.ArrayList[A]()
      def add(a: A): Unit = c.add(a): Unit
      def result(): ju.ArrayList[A] = c

  given linkedListFactory: [A] => JFactory[A, ju.LinkedList[A]] = new:
    def newBuilder = new JBuilder[A, ju.LinkedList[A]]:
      private val c = new ju.LinkedList[A]()
      def add(a: A): Unit = c.add(a): Unit
      def result(): ju.LinkedList[A] = c

  given hashSetFactory: [A] => JFactory[A, ju.HashSet[A]] = new:
    def newBuilder = new JBuilder[A, ju.HashSet[A]]:
      private val c = new ju.HashSet[A]()
      def add(a: A): Unit = c.add(a): Unit
      def result(): ju.HashSet[A] = c

  given linkedHashSetFactory: [A] => JFactory[A, ju.LinkedHashSet[A]] = new:
    def newBuilder = new JBuilder[A, ju.LinkedHashSet[A]]:
      private val c = new ju.LinkedHashSet[A]()
      def add(a: A): Unit = c.add(a): Unit
      def result(): ju.LinkedHashSet[A] = c

  given treeSetFactory: [A] => JFactory[A, ju.TreeSet[A]] = new:
    def newBuilder = new JBuilder[A, ju.TreeSet[A]]:
      private val c = new ju.TreeSet[A]()
      def add(a: A): Unit = c.add(a): Unit
      def result(): ju.TreeSet[A] = c

  given jCollectionCodec: [A: MCodec, C <: ju.Collection[A]] => (fac: JFactory[A, C]) => ListCodec[C]:
    def writeList(out: ListOutput^, value: C)(using Raise[WriteFailure]): Unit =
      value.asScala.foreach(element => out.writeElement(MCodec.write(_, element)))
    def readList(in: ListInput^)(using Raise[ReadFailure]): C =
      val b = fac.newBuilder
      var idx = 0
      while in.hasNext do
        val at = idx
        b.add(in.withElement(element => withIndex(at)(MCodec.read[A](element))))
        idx += 1
      b.result()

  trait JMapFactory[K, V, M]:
    def newBuilder: JMapBuilder[K, V, M]

  trait JMapBuilder[K, V, M]:
    def put(k: K, v: V): Unit
    def result(): M

  given hashMapFactory: [K, V] => JMapFactory[K, V, ju.HashMap[K, V]] = new:
    def newBuilder = new JMapBuilder[K, V, ju.HashMap[K, V]]:
      private val m = new ju.HashMap[K, V]()
      def put(k: K, v: V): Unit = m.put(k, v): Unit
      def result(): ju.HashMap[K, V] = m

  given linkedHashMapFactory: [K, V] => JMapFactory[K, V, ju.LinkedHashMap[K, V]] = new:
    def newBuilder = new JMapBuilder[K, V, ju.LinkedHashMap[K, V]]:
      private val m = new ju.LinkedHashMap[K, V]()
      def put(k: K, v: V): Unit = m.put(k, v): Unit
      def result(): ju.LinkedHashMap[K, V] = m

  given treeMapFactory: [K, V] => JMapFactory[K, V, ju.TreeMap[K, V]] = new:
    def newBuilder = new JMapBuilder[K, V, ju.TreeMap[K, V]]:
      private val m = new ju.TreeMap[K, V]()
      def put(k: K, v: V): Unit = m.put(k, v): Unit
      def result(): ju.TreeMap[K, V] = m

  given jMapCodec: [K: MKeyCodec as kc, V: MCodec, M <: ju.Map[K, V]] => (fac: JMapFactory[K, V, M]) => ObjectCodec[M]:
    def writeObject(out: ObjectOutput^, m: M)(using Raise[WriteFailure]): Unit =
      m.asScala.foreach((k, v) => out.writeField(kc.writeKey(k))(MCodec.write(_, v)))
    def readObject(in: ObjectInput^)(using Raise[ReadFailure]): M =
      val b = fac.newBuilder
      while in.hasNext do in.withField[Unit](f => b.put(kc.readKey(f.fieldName), withKey(f.fieldName)(MCodec.read[V](f))))
      b.result()
