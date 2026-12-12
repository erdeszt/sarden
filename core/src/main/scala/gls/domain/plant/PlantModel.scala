package gls.domain.plant

import upickle.default.*
import gls.domain.*
import org.virtuslab.yaml.*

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
    description: String,
) derives Reader,
      Writer,
      YamlCodec
