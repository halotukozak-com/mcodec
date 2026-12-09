// Lives in another package on purpose: the inline derivation expands here, so it must not rely on members that only
// the `halotukozak.mcodec` package can see.
package outside

import halotukozak.mcodec.*

enum Shape derives MCodec:
  case Circle(r: Int)
  case Dot

@halotukozak.mcodec.annotation.stringEnum
enum Color derives MCodec:
  case Red, Green

class OutsidePackageDerivationTest extends munit.FunSuite:
  test("derives from another package"):
    assert(MCodec[Shape] != null)
    assert(MCodec[Color] != null)
