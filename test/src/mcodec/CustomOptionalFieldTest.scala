package halotukozak.mcodec

// capture and separation checking are off here: `Array` capture sets, `Tuple.Map` does not reduce
// https://github.com/halotukozak-com/mcodec/issues/180
// https://github.com/halotukozak-com/mcodec/issues/183

import halotukozak.commons.SingletonBranch
import halotukozak.made.annotation.optionalParam

// A type of our own that has a SingletonBranch is optional with @optionalParam, like Option.
enum Slot[+A]:
  case Empty extends Slot[Nothing]
  case Full(value: A)

object Slot:
  given SingletonBranch[Slot]:
    type Failed[T] = Slot.Empty.type
    type Valued[T] = Slot.Full[T]
    def fromValue[T](a: T): Slot.Full[T] = Slot.Full(a)
    def empty[T]: Slot.Empty.type = Slot.Empty
    def value[A](elem: Slot[A]): A = elem match
      case Slot.Full(value) => value
      case Slot.Empty => throw java.util.NoSuchElementException("value on Empty")
    def hasValue[A](elem: Slot[A]): Boolean = elem != Slot.Empty
    def hasError[A](elem: Slot[A]): Boolean = elem == Slot.Empty
    def error[A](elem: Slot[A]): Null = null

  given [A: MCodec] => MCodec[Slot[A]] =
    MCodec[Option[A]].transformed[Slot[A]](_.fold(Slot.Empty)(Slot.Full(_)))(_ match
      case Slot.Full(value) => Some(value)
      case Slot.Empty => None)

class CustomOptionalFieldTest extends munit.FunSuite, JsonConv:

  case class P(a: String, @optionalParam s: Slot[Int]) derives MCodec

  test("an empty field of a custom type is omitted on write"):
    assertEquals(P("k", Slot.Empty).toJson, """{"a":"k"}""")

  test("a full field is written"):
    assertEquals(P("k", Slot.Full(3)).toJson, """{"a":"k","s":3}""")

  test("a missing field reads as the empty value"):
    assertEquals(fromJson[P]("""{"a":"k"}"""), P("k", Slot.Empty))
