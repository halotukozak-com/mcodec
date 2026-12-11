package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking

import halotukozak.commons.raise.*

enum PathSegment:
  case Field(name: String)
  case Index(i: Int)
  case Key(key: String)
  case Case(name: String)

object PathSegment:
  def render(path: List[PathSegment]): String =
    val sb = new StringBuilder
    var first = true
    path.foreach:
      case Field(n) =>
        if !first then sb.append('.')
        sb.append(n)
        first = false
      case Case(n) =>
        if !first then sb.append('.')
        sb.append(n)
        first = false
      case Index(i) => sb.append('[').append(i).append(']'): Unit
      case Key(k) => sb.append('[').append(k).append(']'): Unit
    sb.toString

class ReadFailure protected (
  val reason: String,
  val path: List[PathSegment],
  val rootType: String | Null,
  cause: Throwable | Null,
) extends RuntimeException(ReadFailure.render(reason, path, rootType), cause):

  def this(msg: String) = this(msg, Nil, null, null)
  def this(msg: String, cause: Throwable | Null) = this(msg, Nil, null, cause)

  // Subtype-preserving reconstruction: typed subclasses override to return their own
  // type so prepend/withRootType keep the dynamic subtype.
  protected def rebuild(
    reason: String,
    path: List[PathSegment],
    rootType: String | Null,
    cause: Throwable | Null,
  ): ReadFailure =
    new ReadFailure(reason, path, rootType, cause)

  def prepend(seg: PathSegment): ReadFailure =
    val keptCause = if cause == null then this else cause
    val newPath = seg :: path
    // A plain (untyped) failure adopts the location-typed subclass of the segment wrapping it;
    // a failure that already carries a semantic/location type keeps it.
    if getClass eq classOf[ReadFailure] then ReadFailure.bySegment(seg, reason, newPath, rootType, keptCause)
    else rebuild(reason, newPath, rootType, keptCause)

  def withRootType(t: String): ReadFailure =
    rebuild(reason, path, t, cause)

  override def fillInStackTrace(): Throwable =
    if cause == null then super.fillInStackTrace() else this

object ReadFailure:
  def render(reason: String, path: List[PathSegment], rootType: String | Null): String =
    val rt = rootType match
      case null => "value"
      case t => t
    if path.isEmpty then s"Failed to read $rt: $reason"
    else s"Failed to read $rt at ${PathSegment.render(path)}: $reason"

  private def bySegment(
    seg: PathSegment,
    reason: String,
    path: List[PathSegment],
    rootType: String | Null,
    cause: Throwable | Null,
  ): ReadFailure = seg match
    case _: PathSegment.Field => new FieldReadFailed(reason, path, rootType, cause)
    case _: PathSegment.Index => new ListElementReadFailed(reason, path, rootType, cause)
    case _: PathSegment.Key => new MapFieldReadFailed(reason, path, rootType, cause)
    case _: PathSegment.Case => new CaseReadFailed(reason, path, rootType, cause)

final class MissingField protected (
  msg: String,
  at: List[PathSegment],
  root: String | Null,
  cause: Throwable | Null,
) extends ReadFailure(msg, at, root, cause):
  def this(msg: String) = this(msg, Nil, null, null)
  override protected def rebuild(
    reason: String,
    path: List[PathSegment],
    rootType: String | Null,
    cause: Throwable | Null,
  ): ReadFailure =
    new MissingField(reason, path, rootType, cause)

final class UnknownCase protected (
  msg: String,
  at: List[PathSegment],
  root: String | Null,
  cause: Throwable | Null,
) extends ReadFailure(msg, at, root, cause):
  def this(msg: String) = this(msg, Nil, null, null)
  override protected def rebuild(
    reason: String,
    path: List[PathSegment],
    rootType: String | Null,
    cause: Throwable | Null,
  ): ReadFailure =
    new UnknownCase(reason, path, rootType, cause)

final class CaseReadFailed private[mcodec] (
  msg: String,
  at: List[PathSegment],
  root: String | Null,
  cause: Throwable | Null,
) extends ReadFailure(msg, at, root, cause):
  def this(msg: String) = this(msg, Nil, null, null)
  def this(msg: String, cause: Throwable | Null) = this(msg, Nil, null, cause)
  override protected def rebuild(
    reason: String,
    path: List[PathSegment],
    rootType: String | Null,
    cause: Throwable | Null,
  ): ReadFailure =
    new CaseReadFailed(reason, path, rootType, cause)

// No discriminator / empty wrapper where a case was required.
final class MissingCase protected (
  msg: String,
  at: List[PathSegment],
  root: String | Null,
  cause: Throwable | Null,
) extends ReadFailure(msg, at, root, cause):
  def this(msg: String) = this(msg, Nil, null, null)
  override protected def rebuild(
    reason: String,
    path: List[PathSegment],
    rootType: String | Null,
    cause: Throwable | Null,
  ): ReadFailure =
    new MissingCase(reason, path, rootType, cause)

// Discriminated-sum wrapper object had more than the single expected field.
final class NotSingleField protected (
  msg: String,
  at: List[PathSegment],
  root: String | Null,
  cause: Throwable | Null,
) extends ReadFailure(msg, at, root, cause):
  def this(msg: String) = this(msg, Nil, null, null)
  override protected def rebuild(
    reason: String,
    path: List[PathSegment],
    rootType: String | Null,
    cause: Throwable | Null,
  ): ReadFailure =
    new NotSingleField(reason, path, rootType, cause)

// Location-typed failures produced when a plain failure is wrapped by a path segment
// (Field/Index/Key). Case-segment wrapping produces `CaseReadFailed` above.
final class FieldReadFailed private[mcodec] (
  msg: String,
  at: List[PathSegment],
  root: String | Null,
  cause: Throwable | Null,
) extends ReadFailure(msg, at, root, cause):
  def this(msg: String) = this(msg, Nil, null, null)
  override protected def rebuild(
    reason: String,
    path: List[PathSegment],
    rootType: String | Null,
    cause: Throwable | Null,
  ): ReadFailure =
    new FieldReadFailed(reason, path, rootType, cause)

final class ListElementReadFailed private[mcodec] (
  msg: String,
  at: List[PathSegment],
  root: String | Null,
  cause: Throwable | Null,
) extends ReadFailure(msg, at, root, cause):
  def this(msg: String) = this(msg, Nil, null, null)
  override protected def rebuild(
    reason: String,
    path: List[PathSegment],
    rootType: String | Null,
    cause: Throwable | Null,
  ): ReadFailure =
    new ListElementReadFailed(reason, path, rootType, cause)

final class MapFieldReadFailed private[mcodec] (
  msg: String,
  at: List[PathSegment],
  root: String | Null,
  cause: Throwable | Null,
) extends ReadFailure(msg, at, root, cause):
  def this(msg: String) = this(msg, Nil, null, null)
  override protected def rebuild(
    reason: String,
    path: List[PathSegment],
    rootType: String | Null,
    cause: Throwable | Null,
  ): ReadFailure =
    new MapFieldReadFailed(reason, path, rootType, cause)

/**
 * Adds a path segment to every failure raised while reading inside it. One small object per call and no segment built
 * until something is actually raised, because this runs for every field and every list element.
 */
private sealed abstract class SegmentRaise(outer: Raise[ReadFailure]) extends Raise[ReadFailure]:
  protected def segment: PathSegment
  final def raise(failure: ReadFailure): Nothing = outer.raise(failure.prepend(segment))

private final class FieldRaise(outer: Raise[ReadFailure], name: String) extends SegmentRaise(outer):
  protected def segment: PathSegment = PathSegment.Field(name)

private final class IndexRaise(outer: Raise[ReadFailure], index: Int) extends SegmentRaise(outer):
  protected def segment: PathSegment = PathSegment.Index(index)

private final class KeyRaise(outer: Raise[ReadFailure], key: String) extends SegmentRaise(outer):
  protected def segment: PathSegment = PathSegment.Key(key)

private final class CaseRaise(outer: Raise[ReadFailure], name: String) extends SegmentRaise(outer):
  protected def segment: PathSegment = PathSegment.Case(name)

inline def withField[A](inline name: String)(inline body: Raise[ReadFailure] ?=> A)(using outer: Raise[ReadFailure])
  : A =
  body(using new FieldRaise(outer, name))

inline def withIndex[A](inline index: Int)(inline body: Raise[ReadFailure] ?=> A)(using outer: Raise[ReadFailure]): A =
  body(using new IndexRaise(outer, index))

inline def withKey[A](inline key: String)(inline body: Raise[ReadFailure] ?=> A)(using outer: Raise[ReadFailure]): A =
  body(using new KeyRaise(outer, key))

inline def withCase[A](inline name: String)(inline body: Raise[ReadFailure] ?=> A)(using outer: Raise[ReadFailure]): A =
  body(using new CaseRaise(outer, name))

class WriteFailure(msg: String, cause: Throwable | Null) extends RuntimeException(msg, cause):
  def this(msg: String) = this(msg, null)
