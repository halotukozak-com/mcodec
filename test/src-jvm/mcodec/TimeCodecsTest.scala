package halotukozak.mcodec

import java.time as jt

class TimeCodecsTest extends munit.FunSuite:
  private def roundTrip[T: MCodec](value: T, wire: String)(using munit.Location): Unit =
    assertEquals(Json.write(value), s""""$wire"""")
    assertEquals(Json.read[T](s""""$wire""""), value)

  test("Instant is an ISO-8601 string"):
    roundTrip(jt.Instant.parse("2026-12-09T10:15:30Z"), "2026-12-09T10:15:30Z")

  test("local date and time types are ISO-8601 strings"):
    roundTrip(jt.LocalDate.of(2026, 12, 9), "2026-12-09")
    roundTrip(jt.LocalTime.of(10, 15, 30), "10:15:30")
    roundTrip(jt.LocalDateTime.of(2026, 12, 9, 10, 15, 30), "2026-12-09T10:15:30")

  test("zoned types keep their offset and zone"):
    roundTrip(jt.OffsetDateTime.parse("2026-12-09T10:15:30+01:00"), "2026-12-09T10:15:30+01:00")
    roundTrip(
      jt.ZonedDateTime.parse("2026-12-09T10:15:30+01:00[Europe/Warsaw]"),
      "2026-12-09T10:15:30+01:00[Europe/Warsaw]",
    )

  test("Duration, Period, Year and YearMonth"):
    roundTrip(jt.Duration.ofSeconds(90), "PT1M30S")
    roundTrip(jt.Period.of(1, 2, 3), "P1Y2M3D")
    roundTrip(jt.Year.of(2026), "2026")
    roundTrip(jt.YearMonth.of(2026, 12), "2026-12")

  test("a malformed value is a ReadFailure naming the type"):
    val e = intercept[ReadFailure](Json.read[jt.LocalDate](""""not-a-date""""))
    assert(e.getMessage.nn.contains("LocalDate"), e.getMessage)

  test("a time type works inside a derived case class"):
    case class Event(at: jt.Instant, day: jt.LocalDate) derives MCodec
    val e = Event(jt.Instant.parse("2026-12-09T10:15:30Z"), jt.LocalDate.of(2026, 12, 9))
    assertEquals(Json.read[Event](Json.write(e)), e)
