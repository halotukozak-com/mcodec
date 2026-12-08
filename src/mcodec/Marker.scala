package halotukozak.mcodec

import language.experimental.captureChecking

// separation checking is off here: it passes on a plain compile, but under coverage instrumentation the lifted
// arguments of the wrappers are reported as hiding `underlying`
// https://github.com/halotukozak-com/mcodec/issues/188
import caps.any

trait Marker

object Marker:
  /**
   * Force-write marker: when present on the Output, `@transientDefault` omission is disabled so
   * every defaulted field is written. GenCodec `IgnoreTransientDefaultMarker` analogue.
   */
  case object IgnoreTransientDefaults extends Marker

extension (out: Output^)
  def withMarkers(markers: Marker*): Output^{any, out} =
    if markers.isEmpty then out else MarkedOutput(out, markers.toSet)

private final class MarkedOutput(underlying: Output^, markers: Set[Marker]) extends Output:
  update def writeNull(): Unit = underlying.writeNull()
  update def writeSimple(): SimpleOutput^{any, this} = underlying.writeSimple()
  update def writeList(): ListOutput^{any, this} = MarkedListOutput(underlying.writeList(), markers)
  update def writeObject(): ObjectOutput^{any, this} = MarkedObjectOutput(underlying.writeObject(), markers)
  override def hasMarker(marker: Marker): Boolean = markers.contains(marker) || underlying.hasMarker(marker)

private final class MarkedListOutput(underlying: ListOutput^, markers: Set[Marker]) extends ListOutput:
  update def writeElement(): Output^{any, this} = MarkedOutput(underlying.writeElement(), markers)
  update def finish(): Unit = underlying.finish()
  override update def declareSize(size: Int): Unit = underlying.declareSize(size)
  override def wantsDeclaredSize: Boolean = underlying.wantsDeclaredSize
  override def knownSize: Int = underlying.knownSize
  override def hasMarker(marker: Marker): Boolean = markers.contains(marker) || underlying.hasMarker(marker)

private final class MarkedObjectOutput(underlying: ObjectOutput^, markers: Set[Marker]) extends ObjectOutput:
  update def writeField(key: String): Output^{any, this} = MarkedOutput(underlying.writeField(key), markers)
  update def finish(): Unit = underlying.finish()
  override update def declareSize(size: Int): Unit = underlying.declareSize(size)
  override def wantsDeclaredSize: Boolean = underlying.wantsDeclaredSize
  override def knownSize: Int = underlying.knownSize
  override def hasMarker(marker: Marker): Boolean = markers.contains(marker) || underlying.hasMarker(marker)
