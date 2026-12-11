package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import java.time as jt
import java.time.format.DateTimeParseException
import halotukozak.commons.raise.*

// JVM-only, like jEnumCodec: Scala.js has no java.time without an extra library, and a given that mentions it would
// break the link step of every JS user. Each type is written as its ISO-8601 string (`toString`) and read with the
// type's own `parse`.
private def iso[T](typeName: String)(parse: String -> T): SimpleCodec[T] = new SimpleCodec[T]:
  def readSimple(in: SimpleInput^)(using Raise[ReadFailure]): T =
    val text = in.readString()
    try parse(text)
    catch case e: DateTimeParseException => raise(ReadFailure(s"invalid $typeName: $text", e))
  def writeSimple(out: SimpleOutput^, v: T)(using Raise[WriteFailure]): Unit = out.writeString(v.toString)

given instantCodec: SimpleCodec[jt.Instant] = iso("Instant")(jt.Instant.parse(_).nn)
given localDateCodec: SimpleCodec[jt.LocalDate] = iso("LocalDate")(jt.LocalDate.parse(_).nn)
given localTimeCodec: SimpleCodec[jt.LocalTime] = iso("LocalTime")(jt.LocalTime.parse(_).nn)
given localDateTimeCodec: SimpleCodec[jt.LocalDateTime] = iso("LocalDateTime")(jt.LocalDateTime.parse(_).nn)
given offsetDateTimeCodec: SimpleCodec[jt.OffsetDateTime] = iso("OffsetDateTime")(jt.OffsetDateTime.parse(_).nn)
given zonedDateTimeCodec: SimpleCodec[jt.ZonedDateTime] = iso("ZonedDateTime")(jt.ZonedDateTime.parse(_).nn)
given durationCodec: SimpleCodec[jt.Duration] = iso("Duration")(jt.Duration.parse(_).nn)
given periodCodec: SimpleCodec[jt.Period] = iso("Period")(jt.Period.parse(_).nn)
given yearCodec: SimpleCodec[jt.Year] = iso("Year")(jt.Year.parse(_).nn)
given yearMonthCodec: SimpleCodec[jt.YearMonth] = iso("YearMonth")(jt.YearMonth.parse(_).nn)
