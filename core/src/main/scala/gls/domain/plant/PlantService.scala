package gls.domain.plant

import scala.io.Source
import scala.util.Using

import org.virtuslab.yaml.*

trait PlantService {
  def getPlants(): Vector[Plant]
}

class LivePlantService() extends PlantService {

  override def getPlants(): Vector[Plant] = {
    readPlantDB().values.toVector
  }

  // TODO: Nicer error handling
  private def readPlantDB(): Map[String, Plant] = {
    Using(Source.fromResource("plant_db.yaml")) { rawPlantDb =>
      rawPlantDb.getLines().mkString("\n").as[Map[String, Plant]] match {
        case Right(plantDb) => plantDb
        case Left(error)    => throw new Exception(s"Corrupted plant db: ${error}")
      }
    } match {
      case scala.util.Success(plantDb) => plantDb
      case scala.util.Failure(error)   => throw new Exception(s"Can't read plant db: ${error}")
    }
  }

}
