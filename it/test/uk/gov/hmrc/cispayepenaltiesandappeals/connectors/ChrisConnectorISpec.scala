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

package uk.gov.hmrc.cispayepenaltiesandappeals.connectors

import com.github.tomakehurst.wiremock.client.WireMock.*
import org.scalatest.BeforeAndAfterEach
import org.scalatest.concurrent.{IntegrationPatience, ScalaFutures}
import org.scalatest.matchers.must.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.http.Status.*
import uk.gov.hmrc.cispayepenaltiesandappeals.itUtil.ApplicationWithWiremock
import uk.gov.hmrc.cispayepenaltiesandappeals.models.*
import uk.gov.hmrc.http.HeaderCarrier

import java.time.LocalDate

class ChrisConnectorISpec extends AnyWordSpec
  with Matchers
  with ScalaFutures
  with IntegrationPatience
  with ApplicationWithWiremock
  with BeforeAndAfterEach {

  implicit val hc: HeaderCarrier = HeaderCarrier()

  private val connector: ChrisConnector = app.injector.instanceOf[ChrisConnector]

  def successEnvelope(
                       acknowledgmentReference: String = "ABCDEFGHIJKLMNO",
                       receivedTimestamp: String = "2026-09-10T10:00:01Z"
                     ): String = {
    s"""<Envelope xmlns="http://www.hmrc.gov.uk/iforms-channel/submission/envelope/response/1">
       |  <Header>
       |    <ReceivedTimestamp>$receivedTimestamp</ReceivedTimestamp>
       |    <Form>mgd-return-i/1</Form>
       |  </Header>
       |  <Body>
       |    <Success>
       |      <AcknowledgmentReference>$acknowledgmentReference</AcknowledgmentReference>
       |      <Message>Your submission was received successfully</Message>
       |    </Success>
       |  </Body>
       |</Envelope>""".stripMargin
  }

  private val credentialId = "cred-1234567890"
  private val userType = "Other"

  // CIS
  "submitCisAppeal" should {

    val url = "/iforms-channel/form/cis-penaltyappeal-i/version/1"

    val payload = SubmitAppealRequest(
      penaltyType = "C",
      penaltyId = 100000001L,
      additionalInformation = Some("Dog ate homework"),
      reasonCode = "18",
      excuseEndDate = Some(LocalDate.of(2025, 1, 1)),
      appellantType = "Contractor"
    )

    "return SubmitAppealResponse when Chris returns OK with valid JSON" in {
      stubFor(
        post(urlPathEqualTo(url))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withHeader("Content-Type", "application/xml")
              .withBody(successEnvelope())
          )
      )

      val result = connector.submitCisAppeal(payload, userType, credentialId).futureValue

      result.acknowledgementReference mustBe "ABCDEFGHIJKLMNO"
      result.submissionTimestamp mustBe "2026-09-10T10:00:01Z"
    }

    "propagate an upstream error when BE returns 500: INTERNAL_SERVER_ERROR" in {
      stubFor(
        post(urlPathEqualTo(url))
          .willReturn(
            aResponse()
              .withStatus(INTERNAL_SERVER_ERROR)
              .withHeader("Content-Type", "application/xml")
              .withBody(successEnvelope())
          )
      )

      val ex = intercept[Exception] {
        connector.submitCisAppeal(payload, userType, credentialId).futureValue
      }
      ex.getMessage must include("500")
    }

    "propagate an upstream error when BE returns 400: BAD_REQUEST" in {
      stubFor(
        post(urlEqualTo(url))
          .willReturn(
            aResponse()
              .withStatus(BAD_REQUEST)
              .withHeader("Content-Type", "application/xml")
              .withBody(successEnvelope())
          )
      )

      val ex = intercept[Exception] {
        connector.submitCisAppeal(payload, userType, credentialId).futureValue
      }
      ex.getMessage must include("400")
    }

    "propagate Exception when BE returns 200 but doesn't contain expected elements" in {
      stubFor(
        post(urlEqualTo(url))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withHeader("Content-Type", "application/xml")
              .withBody("<unexpected/>")
          )
      )

      val ex = intercept[Exception] {
        connector.submitCisAppeal(payload, userType, credentialId).futureValue
      }

      ex mustBe a[RuntimeException]
    }
  }

}
