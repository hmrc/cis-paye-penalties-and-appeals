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

import uk.gov.hmrc.cispayepenaltiesandappeals.itUtil.ApplicationWithWiremock
import org.scalatestplus.play.guice.GuiceOneServerPerSuite
import play.api.http.Status
import play.api.http.Status.{CREATED, FORBIDDEN, NOT_FOUND, OK}
import play.api.libs.json.Json
import play.api.libs.ws.JsonBodyWritables.writeableOf_JsValue
import uk.gov.hmrc.cispayepenaltiesandappeals.base.BaseSpec
import uk.gov.hmrc.cispayepenaltiesandappeals.models.*

import java.time.LocalDate

class ManageCisControllerISpec extends BaseSpec
  with GuiceOneServerPerSuite with ApplicationWithWiremock {

  val servicePrefix = s"http://localhost:$port/cis-paye-penalties-and-appeals"
  lazy val createCisAppealUrl = s"$servicePrefix/cis/appeal"
  lazy val getCisAppealablePenaltiesUrl = s"$servicePrefix/cis/penalties"
  lazy val getAppealablePenaltyUrl = s"$servicePrefix/cis/penalty"
  lazy val getCisTaxpayerUrl = s"$servicePrefix/cis/taxpayer"
  lazy val getCisPenaltiesAllowedUrl = s"$servicePrefix/cis/penalties/access-allowed"
  val getCisTaxpayerProxyUrl = "/rds-datacache-proxy/cis-taxpayer"

  def stubCreateAppealResponse(): Unit = {
    stubPost("/rds-datacache-proxy/pas/cis/appeal", Status.CREATED,
      Json.toJson(CreateAppealResponse(created = true)).toString)
  }

  def stubGetCisAppealablePenaltiesResponse(): Unit = {
    stubPost("/rds-datacache-proxy/pas/cis/penalties", Status.OK,
      Json.toJson(GetAppealablePenaltiesResponse(
        total = 2,
        appealablePenalties = List(
          GetAppealablePenaltyItem(
            penaltyId = 10001,
            issueDate = LocalDate.of(2023, 1, 1),
            taxPeriodEndDate = LocalDate.of(2023, 4, 1),
            penaltyType = "CIS3",
            penaltyAmount = BigDecimal(999.23)
          ),
          GetAppealablePenaltyItem(
            penaltyId = 10002,
            issueDate = LocalDate.of(2026, 2, 20),
            taxPeriodEndDate = LocalDate.of(2026, 1, 5),
            penaltyType = "CIS5",
            penaltyAmount = BigDecimal(928.23)
          )
        )
      )).toString)
  }

  def stubGetAppealablePenaltyResponse(): Unit = {
    stubPost("/rds-datacache-proxy/pas/cis/penalty", Status.OK,
      Json.toJson(GetAppealablePenaltyResponse(
        issueDate = LocalDate.of(2023, 1, 1),
        taxPeriodEndDate = LocalDate.of(2023, 4, 1),
        penaltyType = "CIS003",
        penaltyAmount = BigDecimal(999.23)
      )).toString)
  }

  def stubGetCisTaxpayerResponse(): Unit = {
    stubPost(getCisTaxpayerProxyUrl, Status.OK,
      Json.toJson(GetCisTaxpayerResponse(
        uniqueId = "1000123",
        taxOfficeNumber = "123",
        taxOfficeRef = "AB456",
        aoDistrict = Some("123"),
        aoPayType = Some("P"),
        aoCheckCode = Some("X"),
        aoReference = Some("00123456"),
        validBusinessAddr = None,
        correlation = None,
        ggAgentId = None,
        employerName1 = None,
        employerName2 = None,
        agentOwnRef = None,
        schemeName = Some("ABC Builders Ltd"),
        utr = Some("1234567890"),
        enrolledSig = None
      )).toString)
  }

  def stubGetPenaltyAllowedResponse(): Unit = {
    stubPost("/rds-datacache-proxy/pas/cis/penalties/access-allowed", Status.OK,
      Json.toJson(GetPenaltyAllowedResponse(allowed = true)).toString)
  }

  "ManageCisController" should {

    "call createCisAppeal" when {

      "return a 201:Created:: authorised request" in {
        stubAuthorised()
        stubCreateAppealResponse()
        val jsonBody = Json.toJson(
          CreateAppealRequest(penaltyId = 1L))

        val result = wsClient.url(createCisAppealUrl)
          .withHttpHeaders("Authorization" -> "Bearer123")
          .post(jsonBody)

        result.status shouldBe CREATED
      }

      "return a 403:Forbidden:: unauthorised request" in {
        stubUnauthorised()
        stubCreateAppealResponse()
        val jsonBody = Json.toJson(
          CreateAppealRequest(penaltyId = 1L))

        val result = wsClient.url(createCisAppealUrl)
          .withHttpHeaders("Authorization" -> "Bearer123")
          .post(jsonBody)

        result.status shouldBe FORBIDDEN
      }
    }

    "call getCisAppealablePenalties" when {

      "return a 200:Ok:: authorised request" in {
        stubAuthorised()
        stubGetCisAppealablePenaltiesResponse()
        val jsonBody = Json.toJson(
          GetAppealablePenaltiesRequest(
            hmrcOfficeNumber = "123",
            schemeReferenceNumber = "AB456",
            startRow = 1L,
            endRow = 10L
          ))

        val result = wsClient.url(getCisAppealablePenaltiesUrl)
          .withHttpHeaders("Authorization" -> "Bearer123")
          .post(jsonBody)

        result.status shouldBe OK
      }

      "return a 403:Forbidden:: unauthorised request" in {
        stubUnauthorised()
        stubGetCisAppealablePenaltiesResponse()
        val jsonBody = Json.toJson(
          GetAppealablePenaltiesRequest(
            hmrcOfficeNumber = "123",
            schemeReferenceNumber = "AB456",
            startRow = 1,
            endRow = 10
          ))

        val result = wsClient.url(getCisAppealablePenaltiesUrl)
          .withHttpHeaders("Authorization" -> "Bearer123")
          .post(jsonBody)

        result.status shouldBe FORBIDDEN
      }
    }

    "call getCisAppealablePenalty" when {

      val testRequest = GetAppealablePenaltyRequest(
        penaltyId = 1L,
        hmrcOfficeNumber = "840123",
        schemeReferenceNumber = "098345"
      )

      "return a 200:OK:: authorised request" in {
        stubAuthorised()
        stubGetAppealablePenaltyResponse()
        val jsonBody = Json.toJson(testRequest)

        val result = wsClient.url(getAppealablePenaltyUrl)
          .withHttpHeaders("Authorization" -> "Bearer123")
          .post(jsonBody)

        result.status shouldBe OK
      }

      "return a 403:Forbidden:: unauthorised request" in {
        stubUnauthorised()
        stubGetAppealablePenaltyResponse()
        val jsonBody = Json.toJson(testRequest)

        val result = wsClient.url(getAppealablePenaltyUrl)
          .withHttpHeaders("Authorization" -> "Bearer123")
          .post(jsonBody)

        result.status shouldBe FORBIDDEN
      }
    }

    "call getCisTaxpayer" when {

      val testRequest = GetTaxpayerRequest(
        hmrcOfficeNumber = "123",
        schemeReferenceNumber = "AB456"
      )

      "return a 200:OK:: authorised request" in {
        stubAuthorised()
        stubGetCisTaxpayerResponse()
        val jsonBody = Json.toJson(testRequest)

        val result = wsClient.url(getCisTaxpayerUrl)
          .withHttpHeaders("Authorization" -> "Bearer123")
          .post(jsonBody)

        result.status shouldBe OK
      }

      "return a 403:Forbidden:: unauthorised request" in {
        stubUnauthorised()
        stubGetCisTaxpayerResponse()
        val jsonBody = Json.toJson(testRequest)

        val result = wsClient.url(getCisTaxpayerUrl)
          .withHttpHeaders("Authorization" -> "Bearer123")
          .post(jsonBody)

        result.status shouldBe FORBIDDEN
      }

      "return a 404:NotFound:: authorised request when taxpayer does not exist" in {
        stubAuthorised()
        stubPost(getCisTaxpayerProxyUrl, Status.NOT_FOUND,
          Json.obj("message" -> "CIS taxpayer not found").toString)
        val jsonBody = Json.toJson(testRequest)

        val result = wsClient.url(getCisTaxpayerUrl)
          .withHttpHeaders("Authorization" -> "Bearer123")
          .post(jsonBody)

        result.status shouldBe NOT_FOUND
      }
    }

    "call getCisPenaltyAllowed" when {

      "return a 200:Ok:: authorised request" in {
        stubAuthorised()
        stubGetPenaltyAllowedResponse()
        val jsonBody = Json.toJson(
          GetPenaltyAllowedRequest(
            hmrcOfficeNumber = 1L,
            schemeReferenceNumber = "hdz",
            penaltyId = 1L
          ))

        val result = wsClient.url(getCisPenaltiesAllowedUrl)
          .withHttpHeaders("Authorization" -> "Bearer123")
          .post(jsonBody)

        result.status shouldBe OK
      }

      "return a 403:Forbidden:: unauthorised request" in {
        stubUnauthorised()
        stubGetPenaltyAllowedResponse()
        val jsonBody = Json.toJson(
          GetPenaltyAllowedRequest(
            hmrcOfficeNumber = 1L,
            schemeReferenceNumber = "hdz",
            penaltyId = 1L
          ))

        val result = wsClient.url(getCisPenaltiesAllowedUrl)
          .withHttpHeaders("Authorization" -> "Bearer123")
          .post(jsonBody)

        result.status shouldBe FORBIDDEN
      }
    }

    "call getCisAppealablePenalties as an agent" when {

      val agentStatusUrl =
        "/rds-datacache-proxy/pas/agent/clientlist/status?credentialId=credId&serviceName=CIS&gracePeriod=14400"
      val agentHasClientUrl =
        "/rds-datacache-proxy/pas/agent/clientlist/clients/status?irAgentId=123456&credentialId=credId&taxOfficeNumber=123&taxOfficeReference=AB456&serviceName=CIS"

      val penaltiesBody = Json.toJson(
        GetAppealablePenaltiesRequest(
          hmrcOfficeNumber = "123",
          schemeReferenceNumber = "AB456",
          startRow = 1L,
          endRow = 10L
        ))

      def post() =
        wsClient.url(getCisAppealablePenaltiesUrl)
          .withHttpHeaders("Authorization" -> "Bearer123")
          .post(penaltiesBody)

      "return a 200:Ok:: agent acts for the client" in {
        stubAuthorisedAgent()
        stubGet(agentStatusUrl, OK, """{"status":"Succeeded"}""")
        stubGet(agentHasClientUrl, OK, """{"hasClient":true}""")
        stubGetCisAppealablePenaltiesResponse()

        post().status shouldBe OK
      }

      "return a 403:Forbidden:: agent does not act for the client" in {
        stubAuthorisedAgent()
        stubGet(agentStatusUrl, OK, """{"status":"Succeeded"}""")
        stubGet(agentHasClientUrl, OK, """{"hasClient":false}""")
        stubGetCisAppealablePenaltiesResponse()

        post().status shouldBe FORBIDDEN
      }

      "return a 403:Forbidden:: agent has no activated IR-PAYE-AGENT enrolment" in {
        stubAuthorisedAgentWithoutEnrolment()
        stubGetCisAppealablePenaltiesResponse()

        post().status shouldBe FORBIDDEN
      }

      "return a 403:Forbidden:: individual" in {
        stubAuthorisedIndividual()
        stubGetCisAppealablePenaltiesResponse()

        post().status shouldBe FORBIDDEN
      }
    }
  }
}
