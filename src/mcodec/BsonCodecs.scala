package halotukozak.mcodec

import language.experimental.captureChecking
import language.experimental.separationChecking
import halotukozak.commons.raise.*

/**
 * Manual codecs for BSON-native types with no natural JSON/CBOR representation. Each detects
 * whether it is running against the BSON backend (via the `BsonExtOutput`/`BsonExtInput`
 * opportunistic capability the BSON value-position reader/writer implements) and uses the
 * native BSON type tag there; on every other backend it falls back to a plain string (or, for
 * `BsonRegex`, a two-field object) encoding.
 */
trait BsonCodecs:
  this: MCodec.type =>

  given MCodec[ObjectId]:
    def read(in: Input^)(using Raise[ReadFailure]): ObjectId = in match
      case b: BsonExtInput => ObjectId(b.readObjectId())
      case _ => ObjectId.fromHex(MCodec.read[String](in))
    def write(out: Output^, v: ObjectId)(using Raise[WriteFailure]): Unit = out match
      case b: BsonExtOutput => b.writeObjectId(v.bytes)
      case _ => MCodec.write(out, v.toHexString)

  given MCodec[BsonRegex]:
    def read(in: Input^)(using Raise[ReadFailure]): BsonRegex = in match
      case b: BsonExtInput =>
        val (pattern, options) = b.readRegexValue()
        BsonRegex(pattern, options)
      case _ =>
        val oi = in.readObject()
        var pattern: String | Null = null
        var options: String | Null = null
        while oi.hasNext do
          oi.withField[Unit]: f =>
            f.fieldName match
              case "pattern" => pattern = MCodec.read[String](f)
              case "options" => options = MCodec.read[String](f)
              case _ => f.skip()
        (pattern, options) match
          case (p: String, o: String) => BsonRegex(p, o)
          case _ => raise(ReadFailure("BsonRegex requires both 'pattern' and 'options' fields"))
    def write(out: Output^, v: BsonRegex)(using Raise[WriteFailure]): Unit = out match
      case b: BsonExtOutput => b.writeRegexValue(v.pattern, v.options)
      case _ =>
        val oo = out.writeObject()
        oo.writeField("pattern")(MCodec.write(_, v.pattern))
        oo.writeField("options")(MCodec.write(_, v.options))
        oo.finish()

  given MCodec[JsCode]:
    def read(in: Input^)(using Raise[ReadFailure]): JsCode = in match
      case b: BsonExtInput => JsCode(b.readJsCode())
      case _ => JsCode(MCodec.read[String](in))
    def write(out: Output^, v: JsCode)(using Raise[WriteFailure]): Unit = out match
      case b: BsonExtOutput => b.writeJsCode(v.code)
      case _ => MCodec.write(out, v.code)

  given MCodec[MinKey.type]:
    def read(in: Input^)(using Raise[ReadFailure]): MinKey.type = in match
      case b: BsonExtInput =>
        b.readMinKey()
        MinKey
      case _ =>
        if MCodec.read[String](in) != "MinKey" then raise(ReadFailure("expected \"MinKey\""))
        MinKey
    def write(out: Output^, v: MinKey.type)(using Raise[WriteFailure]): Unit = out match
      case b: BsonExtOutput => b.writeMinKey()
      case _ => MCodec.write(out, "MinKey")

  given MCodec[MaxKey.type]:
    def read(in: Input^)(using Raise[ReadFailure]): MaxKey.type = in match
      case b: BsonExtInput =>
        b.readMaxKey()
        MaxKey
      case _ =>
        if MCodec.read[String](in) != "MaxKey" then raise(ReadFailure("expected \"MaxKey\""))
        MaxKey
    def write(out: Output^, v: MaxKey.type)(using Raise[WriteFailure]): Unit = out match
      case b: BsonExtOutput => b.writeMaxKey()
      case _ => MCodec.write(out, "MaxKey")
