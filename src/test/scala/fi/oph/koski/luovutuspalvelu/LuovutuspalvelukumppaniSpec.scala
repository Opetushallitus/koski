package fi.oph.koski.luovutuspalvelu

import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

import scala.reflect.runtime.universe._

class LuovutuspalvelukumppaniSpec extends AnyFreeSpec with Matchers {
  "Luovutuspalvelukumppani.kaikki sisältää jokaisen kumppanin, koska muiden rajapintojen esto perustuu siihen" in {
    val kumppanit = typeOf[Luovutuspalvelukumppani].typeSymbol.asClass.knownDirectSubclasses.map(_.name.toString)
    kumppanit should not be empty
    Luovutuspalvelukumppani.kaikki.map(_.toString).toSet should equal(kumppanit)
  }
}
