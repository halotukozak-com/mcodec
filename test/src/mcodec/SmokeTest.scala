package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

class SmokeTest extends munit.FunSuite:
  test("toolchain assembles on Scala 3.8.4-RC3"):
    assertEquals(1 + 1, 2)
