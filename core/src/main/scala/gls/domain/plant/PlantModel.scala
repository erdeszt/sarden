package gls.domain.plant

import org.virtuslab.yaml.*
import upickle.default.*

import gls.domain.*

// TODO: Use dtos instead of deriving codecs here
case class Names(
    english: String,
    hungarian: String,
    latin: String,
) derives Reader,
      Writer,
      YamlCodec

opaque type Family = String
object Family extends Newtype[Family, String] {
  given ReadWriter[Family] = upickle.readwriter[String].bimap(_.unwrap, Family(_))
  given YamlEncoder[Family] = summon[YamlEncoder[String]].mapContra(_.unwrap)
  given YamlDecoder[Family] = summon[YamlDecoder[String]].map(raw => Family(raw))
}

case class Plant(
    names: Names,
    family: Family,
    properties: Map[String, String],
    links: Option[List[String]],
    description: Option[String],
) derives Reader,
      Writer,
      YamlCodec
