/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.cispayepenaltiesandappeals.xml

import com.typesafe.config.ConfigFactory
import org.scalatest.OptionValues
import org.scalatest.matchers.must.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.Configuration
import uk.gov.hmrc.cispayepenaltiesandappeals.config.AppConfig
import uk.gov.hmrc.play.bootstrap.config.ServicesConfig

import java.time.Instant

class ChrisXmlValidatorSpec extends AnyWordSpec with Matchers with OptionValues {

  private def validator(xsdValidation: String): ChrisXmlValidator = {
    val config = Configuration(ConfigFactory.parseString(s"""
      appName = "cis-paye-penalties-and-appeals"
      microservice.services.chris { host = "localhost", port = 9000 }
      microservice.services.rds-datacache-proxy { host = "localhost", port = 6992 }
      client-list { gracePeriodSeconds = 14400, defaultBrowserIntervalMs = 1000, defaultBusinessIntervalsMs = [1000, 5000] }
      chrisXsdValidation { $xsdValidation }
    """))
    new ChrisXmlValidator(new AppConfig(config, new ServicesConfig(config)))
  }

  private val envelope = <Envelope><Body><Anything/></Body></Envelope>

  "ChrisXmlValidator" should {

    "return valid for a form when its XSD is missing" in {
      validator("""some-form = "does-not-exist.xsd"""").validate("some-form", envelope) mustBe Right(envelope)
    }

    "return valid for forms that aren't configured" in {
      validator("").validate("mgd-agentserviceupdate-i", envelope) mustBe Right(envelope)
    }

    "return invalid for an envelope that breaks its form's XSD" in {
      validator("""cis-return-i = "cis-return-i.xsd"""").validate("cis-return-i", envelope).isLeft mustBe true
    }
  }
}
