package gls

import io.vertx.core.*
import org.slf4j.LoggerFactory
import pureconfig.ConfigSource

object Main {

  private val logger = LoggerFactory.getLogger(getClass)

  def main(args: Array[String]): Unit = {
    mainW(args)
  }

  def mainC(args: Array[String]): Unit = {
    import org.virtuslab.yaml.*
    val plantService = gls.domain.plant.LivePlantService()
    val plants = plantService.getPlants()

    println(
      plants
        .filter(_.properties.get("function").exists(_.contains("food")))
        .map(_.names.english)
        .toList
        .sorted
        .mkString("\n"),
    )
    println(s"Number of plants: ${plants.length}")
//    println(plants.asYaml)
  }

  def mainW(args: Array[String]): Unit = {
    ConfigSource.default.load[AppConfig] match {
      case Left(error) =>
        logger.error(s"Failed to load configuration ${error}")
      case Right(appConfig) =>
        val vertx = Vertx.vertx()
        val app = AppVerticle(appConfig)

        vertx
          .deployVerticle(
            app,
            DeploymentOptions().setThreadingModel(ThreadingModel.VIRTUAL_THREAD),
          )
          .await()
        ()
    }
  }

}
