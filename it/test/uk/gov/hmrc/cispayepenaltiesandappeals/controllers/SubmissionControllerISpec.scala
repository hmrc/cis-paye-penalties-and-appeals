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

package uk.gov.hmrc.cispayepenaltiesandappeals.controllers

import org.scalatestplus.play.guice.GuiceOneServerPerSuite
import play.api.http.Status
import play.api.http.Status.{FORBIDDEN, INTERNAL_SERVER_ERROR, OK}
import play.api.libs.json.Json
import play.api.libs.ws.JsonBodyWritables.writeableOf_JsValue
import uk.gov.hmrc.cispayepenaltiesandappeals.base.BaseSpec
import uk.gov.hmrc.cispayepenaltiesandappeals.itUtil.ApplicationWithWiremock
import uk.gov.hmrc.cispayepenaltiesandappeals.models.*

import java.time.LocalDate

class SubmissionControllerISpec extends BaseSpec
  with GuiceOneServerPerSuite with ApplicationWithWiremock {

  val servicePrefix = s"http://localhost:$port/cis-paye-penalties-and-appeals"
  lazy val submitCisAppealUrl = s"$servicePrefix/cis/appeal/submit"

  def stubSubmitAppealResponse(): Unit = {
    stubPost(
      "/iforms-channel/form/cis-penaltyappeal-i/version/1",
      Status.OK,
      successEnvelope()
    )
  }

  def stubCreateAppealResponse(): Unit = {
    stubPost("/rds-datacache-proxy/pas/cis/appeal", Status.CREATED,
      Json.toJson(CreateAppealResponse(created = true)).toString)
  }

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

  "SubmissionController" should {

    val request = SubmitAppealRequest(
      penaltyType = "C",
      penaltyId = 100000001L,
      additionalInformation = Some("Dog ate homework"),
      reasonCode = "18",
      excuseEndDate = Some(LocalDate.of(2025, 1, 1)),
      appellantType = "Contractor"
    )

    "call submitCisAppeal" when {

      "return a 200:OK:: authorised request" in {
        stubAuthorised()
        stubSubmitAppealResponse()
        stubCreateAppealResponse()
        val jsonBody = Json.toJson(request)

        val result = wsClient.url(submitCisAppealUrl)
          .withHttpHeaders("Authorization" -> "Bearer123")
          .post(jsonBody)

        result.status shouldBe OK
      }

      "return a 500:INTERNAL_SERVER_ERROR:: authorised valid request with invalid xsd (8 digit penaltyID)" in {
        stubAuthorised()
        stubSubmitAppealResponse()
        stubCreateAppealResponse()
        val jsonBody = Json.toJson(request.copy(penaltyId = 10000001))

        val result = wsClient.url(submitCisAppealUrl)
          .withHttpHeaders("Authorization" -> "Bearer123")
          .post(jsonBody)

        result.status shouldBe INTERNAL_SERVER_ERROR
      }

      "return a 403:Forbidden:: unauthorised request" in {
        stubUnauthorised()
        stubSubmitAppealResponse()
        stubCreateAppealResponse()
        val jsonBody = Json.toJson(request)

        val result = wsClient.url(submitCisAppealUrl)
          .withHttpHeaders("Authorization" -> "Bearer123")
          .post(jsonBody)

        result.status shouldBe FORBIDDEN
      }
    }
  }
}
