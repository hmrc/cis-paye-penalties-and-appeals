/*
 * Copyright 2025 HM Revenue & Customs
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

import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.{verify, verifyNoInteractions, when}
import play.api.http.Status.{BAD_REQUEST, CREATED, FORBIDDEN, INTERNAL_SERVER_ERROR, NOT_FOUND, OK, SERVICE_UNAVAILABLE}
import play.api.libs.json.Json
import play.api.mvc.Result
import play.api.test.Helpers.{contentAsJson, status}
import uk.gov.hmrc.cispayepenaltiesandappeals.base.SpecBase
import uk.gov.hmrc.cispayepenaltiesandappeals.controllers.actions.FakeAgentIdentifierAction
import uk.gov.hmrc.cispayepenaltiesandappeals.models.*
import uk.gov.hmrc.cispayepenaltiesandappeals.services.{AgentAuthorisationService, CisService}
import uk.gov.hmrc.http.{HeaderCarrier, UpstreamErrorResponse}

import java.time.LocalDate
import scala.concurrent.Future

class ManageCisControllerSpec extends SpecBase {

  "ManageCisController" - {

    "POST /cis/appeal (createCisAppeal)" - {

      val testCreateAppealRequest: CreateAppealRequest   = CreateAppealRequest(penaltyId = 1L)
      val testCreateAppealResponse: CreateAppealResponse = CreateAppealResponse(created = true)

      "return CREATED with response when service returns successfully" in new BaseSetup {
        when(mockCisService.createCisAppeal(eqTo(testCreateAppealRequest))(any[HeaderCarrier]))
          .thenReturn(Future.successful(testCreateAppealResponse))

        val result: Future[Result] = controller.createCisAppeal()(fakeRequest.withBody(Json.toJson(testCreateAppealRequest)))

        status(result) mustBe CREATED
        contentAsJson(result) mustBe Json.toJson(testCreateAppealResponse)
        verify(mockCisService).createCisAppeal(eqTo(testCreateAppealRequest))(any[HeaderCarrier])
      }

      "return BAD_REQUEST with message when given an invalid json body" in new BaseSetup {
        val result: Future[Result] = controller.createCisAppeal()(fakeRequest.withBody(Json.obj("invalid" -> "data")))

        status(result) mustBe BAD_REQUEST
        (contentAsJson(result) \ "message").as[String] mustBe "Invalid payload"
        (contentAsJson(result) \ "errors").isDefined mustBe true
      }

      "return BAD_REQUEST when required fields are missing" in new BaseSetup {
        val result: Future[Result] = controller.createCisAppeal()(fakeRequest.withBody(Json.obj()))

        status(result) mustBe BAD_REQUEST
        (contentAsJson(result) \ "message").as[String] mustBe "Invalid payload"
      }

      "return 500 Unexpected error on unknown exception" in new BaseSetup {
        when(mockCisService.createCisAppeal(any[CreateAppealRequest])(any[HeaderCarrier]))
          .thenReturn(Future.failed(new RuntimeException("unexpected")))

        val result: Future[Result] = controller.createCisAppeal()(fakeRequest.withBody(Json.toJson(testCreateAppealRequest)))

        status(result) mustBe INTERNAL_SERVER_ERROR
        (contentAsJson(result) \ "message").as[String] mustBe "Unexpected error"
      }
    }

    "POST /cis/penalties (getCisAppealablePenalties)" - {

      val testRequest: GetAppealablePenaltiesRequest = GetAppealablePenaltiesRequest(
        hmrcOfficeNumber = "123",
        schemeReferenceNumber = "AB456",
        startRow = 1L,
        endRow = 10L
      )
      val testResponse: GetAppealablePenaltiesResponse = GetAppealablePenaltiesResponse(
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
      )

      "return OK with response when service returns successfully" in new BaseSetup {
        when(mockCisService.getCisAppealablePenalties(eqTo(testRequest))(any[HeaderCarrier]))
          .thenReturn(Future.successful(testResponse))

        val result: Future[Result] = controller.getCisAppealablePenalties()(fakeRequest.withBody(Json.toJson(testRequest)))

        status(result) mustBe OK
        contentAsJson(result) mustBe Json.toJson(testResponse)
        verify(mockCisService).getCisAppealablePenalties(eqTo(testRequest))(any[HeaderCarrier])
      }

      "return BAD_REQUEST with message when given an invalid json body" in new BaseSetup {
        val result: Future[Result] = controller.getCisAppealablePenalties()(fakeRequest.withBody(Json.obj("invalid" -> "data")))

        status(result) mustBe BAD_REQUEST
        (contentAsJson(result) \ "message").as[String] mustBe "Invalid payload"
        (contentAsJson(result) \ "errors").isDefined mustBe true
      }

      "return BAD_REQUEST when required fields are missing" in new BaseSetup {
        val result: Future[Result] = controller.getCisAppealablePenalties()(fakeRequest.withBody(Json.obj()))

        status(result) mustBe BAD_REQUEST
        (contentAsJson(result) \ "message").as[String] mustBe "Invalid payload"
      }

      "return 500 Unexpected error on unknown exception" in new BaseSetup {
        when(mockCisService.getCisAppealablePenalties(any[GetAppealablePenaltiesRequest])(any[HeaderCarrier]))
          .thenReturn(Future.failed(new RuntimeException("unexpected")))

        val result: Future[Result] = controller.getCisAppealablePenalties()(fakeRequest.withBody(Json.toJson(testRequest)))

        status(result) mustBe INTERNAL_SERVER_ERROR
        (contentAsJson(result) \ "message").as[String] mustBe "Unexpected error"
      }
    }
    "POST /cis/penalty (getCisAppealablePenalty)" - {

      val testRequest = GetAppealablePenaltyRequest(
        penaltyId = 1L,
        hmrcOfficeNumber = "840123",
        schemeReferenceNumber = "098345"
      )

      val testResponse = GetAppealablePenaltyResponse(
        issueDate = LocalDate.of(2023, 1, 1),
        taxPeriodEndDate = LocalDate.of(2023, 4, 1),
        penaltyType = "CIS3",
        penaltyAmount = BigDecimal(999.23)
      )

      "return OK with response when service returns successfully" in new BaseSetup {
        when(mockCisService.getCisAppealablePenalty(eqTo(testRequest))(any[HeaderCarrier]))
          .thenReturn(Future.successful(testResponse))

        val result: Future[Result] = controller.getCisAppealablePenalty()(fakeRequest.withBody(Json.toJson(testRequest)))

        status(result) mustBe OK
        contentAsJson(result) mustBe Json.toJson(testResponse)
        verify(mockCisService).getCisAppealablePenalty(eqTo(testRequest))(any[HeaderCarrier])
      }

      "return BAD_REQUEST with message when given an invalid json body" in new BaseSetup {
        val result: Future[Result] = controller.getCisAppealablePenalty()(fakeRequest.withBody(Json.obj("invalid" -> "data")))

        status(result) mustBe BAD_REQUEST
        (contentAsJson(result) \ "message").as[String] mustBe "Invalid payload"
        (contentAsJson(result) \ "errors").isDefined mustBe true
      }

      "return BAD_REQUEST when required fields are missing" in new BaseSetup {
        val result: Future[Result] = controller.getCisAppealablePenalty()(fakeRequest.withBody(Json.obj()))

        status(result) mustBe BAD_REQUEST
        (contentAsJson(result) \ "message").as[String] mustBe "Invalid payload"
      }

      "return 500 Unexpected error on unknown exception" in new BaseSetup {
        when(mockCisService.getCisAppealablePenalty(any[GetAppealablePenaltyRequest])(any[HeaderCarrier]))
          .thenReturn(Future.failed(new RuntimeException("unexpected")))

        val result: Future[Result] = controller.getCisAppealablePenalty()(fakeRequest.withBody(Json.toJson(testRequest)))

        status(result) mustBe INTERNAL_SERVER_ERROR
        (contentAsJson(result) \ "message").as[String] mustBe "Unexpected error"
      }
    }

    "POST /cis/taxpayer (getCisTaxpayer)" - {

      val testRequest = GetTaxpayerRequest(
        hmrcOfficeNumber = "123",
        schemeReferenceNumber = "AB456"
      )

      val testResponse = GetCisTaxpayerResponse(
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
        employerName1 = Some("ABC"),
        employerName2 = None,
        agentOwnRef = None,
        schemeName = Some("ABC Builders Ltd"),
        utr = Some("1234567890"),
        enrolledSig = None
      )

      "return OK with response when service returns successfully" in new BaseSetup {
        when(mockCisService.getCisTaxpayer(eqTo(testRequest))(any[HeaderCarrier]))
          .thenReturn(Future.successful(testResponse))

        val result: Future[Result] = controller.getCisTaxpayer()(fakeRequest.withBody(Json.toJson(testRequest)))

        status(result) mustBe OK
        contentAsJson(result) mustBe Json.toJson(testResponse)
        verify(mockCisService).getCisTaxpayer(eqTo(testRequest))(any[HeaderCarrier])
      }

      "return BAD_REQUEST with message when given an invalid json body" in new BaseSetup {
        val result: Future[Result] = controller.getCisTaxpayer()(fakeRequest.withBody(Json.obj("invalid" -> "data")))

        status(result) mustBe BAD_REQUEST
        (contentAsJson(result) \ "message").as[String] mustBe "Invalid payload"
        (contentAsJson(result) \ "errors").isDefined mustBe true
      }

      "return BAD_REQUEST when required fields are missing" in new BaseSetup {
        val result: Future[Result] = controller.getCisTaxpayer()(fakeRequest.withBody(Json.obj()))

        status(result) mustBe BAD_REQUEST
        (contentAsJson(result) \ "message").as[String] mustBe "Invalid payload"
      }

      "return 500 Unexpected error on unknown exception" in new BaseSetup {
        when(mockCisService.getCisTaxpayer(any[GetTaxpayerRequest])(any[HeaderCarrier]))
          .thenReturn(Future.failed(new RuntimeException("unexpected")))

        val result: Future[Result] = controller.getCisTaxpayer()(fakeRequest.withBody(Json.toJson(testRequest)))

        status(result) mustBe INTERNAL_SERVER_ERROR
        (contentAsJson(result) \ "message").as[String] mustBe "Unexpected error"
      }

      "return NOT_FOUND when the taxpayer does not exist" in new BaseSetup {
        when(mockCisService.getCisTaxpayer(any[GetTaxpayerRequest])(any[HeaderCarrier]))
          .thenReturn(Future.failed(UpstreamErrorResponse("CIS taxpayer not found", NOT_FOUND)))

        val result: Future[Result] = controller.getCisTaxpayer()(fakeRequest.withBody(Json.toJson(testRequest)))

        status(result) mustBe NOT_FOUND
        (contentAsJson(result) \ "message").as[String] mustBe "CIS taxpayer not found"
      }

      "return 500 Unexpected error on other upstream errors" in new BaseSetup {
        when(mockCisService.getCisTaxpayer(any[GetTaxpayerRequest])(any[HeaderCarrier]))
          .thenReturn(Future.failed(UpstreamErrorResponse("Service unavailable", SERVICE_UNAVAILABLE)))

        val result: Future[Result] = controller.getCisTaxpayer()(fakeRequest.withBody(Json.toJson(testRequest)))

        status(result) mustBe INTERNAL_SERVER_ERROR
        (contentAsJson(result) \ "message").as[String] mustBe "Unexpected error"
      }
    }
  }

  "ManageCisController when called by an agent" - {

    val client = AgentAuthoriseRequest("123", "AB456")

    "return 403 and not call the service when the agent does not act for the client" in new AgentSetup {
      when(mockAgentAuthorisationService.authoriseCisAgent(any[String], any[String], any[AgentAuthoriseRequest])(any[HeaderCarrier]))
        .thenReturn(Future.successful(AgentAuthorisationResult.NotAuthorised(AgentAuthorisationResult.NoClientRelationship)))

      val result: Future[Result] =
        controller.getCisAppealablePenalties()(fakeRequest.withBody(Json.toJson(GetAppealablePenaltiesRequest("123", "AB456", 1L, 10L))))

      status(result) mustBe FORBIDDEN
      verifyNoInteractions(mockCisService)
    }

    "call the service when the agent acts for the client" in new AgentSetup {
      when(mockAgentAuthorisationService.authoriseCisAgent(eqTo("123456"), eqTo("cred-1"), eqTo(client))(any[HeaderCarrier]))
        .thenReturn(Future.successful(AgentAuthorisationResult.Authorised))
      when(mockCisService.getCisAppealablePenalties(any[GetAppealablePenaltiesRequest])(any[HeaderCarrier]))
        .thenReturn(Future.successful(GetAppealablePenaltiesResponse(total = 0, appealablePenalties = List.empty)))

      val result: Future[Result] =
        controller.getCisAppealablePenalties()(fakeRequest.withBody(Json.toJson(GetAppealablePenaltiesRequest("123", "AB456", 1L, 10L))))

      status(result) mustBe OK
    }

    "send only the penalty id on to the service when an agent creates an appeal" in new AgentSetup {
      when(mockAgentAuthorisationService.authoriseCisAgent(eqTo("123456"), eqTo("cred-1"), eqTo(client))(any[HeaderCarrier]))
        .thenReturn(Future.successful(AgentAuthorisationResult.Authorised))
      when(mockCisService.createCisAppeal(any[CreateAppealRequest])(any[HeaderCarrier]))
        .thenReturn(Future.successful(CreateAppealResponse(created = true)))

      val body = Json.obj("penaltyId" -> 1L, "hmrcOfficeNumber" -> "123", "schemeReferenceNumber" -> "AB456")
      val result: Future[Result] = controller.createCisAppeal()(fakeRequest.withBody(body))

      status(result) mustBe CREATED
      verify(mockCisService).createCisAppeal(eqTo(CreateAppealRequest(penaltyId = 1L)))(any[HeaderCarrier])
    }

    "return 400 and not call the service when an agent creates an appeal without naming the client" in new AgentSetup {
      val result: Future[Result] = controller.createCisAppeal()(fakeRequest.withBody(Json.obj("penaltyId" -> 1L)))

      status(result) mustBe BAD_REQUEST
      verifyNoInteractions(mockCisService)
      verifyNoInteractions(mockAgentAuthorisationService)
    }

    "check access-allowed with a three digit office number" in new AgentSetup {
      when(mockAgentAuthorisationService.authoriseCisAgent(any[String], any[String], any[AgentAuthoriseRequest])(any[HeaderCarrier]))
        .thenReturn(Future.successful(AgentAuthorisationResult.Authorised))
      when(mockCisService.getCisPenaltyAllowed(any[GetPenaltyAllowedRequest])(any[HeaderCarrier]))
        .thenReturn(Future.successful(GetPenaltyAllowedResponse(allowed = true)))

      val result: Future[Result] =
        controller.getCisPenaltyAllowed()(fakeRequest.withBody(Json.toJson(GetPenaltyAllowedRequest(12L, "AB456", 1L))))

      status(result) mustBe OK
      verify(mockAgentAuthorisationService)
        .authoriseCisAgent(eqTo("123456"), eqTo("cred-1"), eqTo(AgentAuthoriseRequest("012", "AB456")))(any[HeaderCarrier])
    }

    "return 500, not a pass, when the client check fails upstream" in new AgentSetup {
      when(mockAgentAuthorisationService.authoriseCisAgent(any[String], any[String], any[AgentAuthoriseRequest])(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("rds down")))

      val result: Future[Result] =
        controller.getCisTaxpayer()(fakeRequest.withBody(Json.toJson(GetTaxpayerRequest("123", "AB456"))))

      status(result) mustBe INTERNAL_SERVER_ERROR
      verifyNoInteractions(mockCisService)
    }
  }

  private trait AgentSetup {
    val mockCisService: CisService = mock[CisService]
    val mockAgentAuthorisationService: AgentAuthorisationService = mock[AgentAuthorisationService]
    val controller = new ManageCisController(cc, new FakeAgentIdentifierAction(bodyParsers), mockCisService, mockAgentAuthorisationService)
  }

  private trait BaseSetup {
    val mockCisService: CisService = mock[CisService]
    val mockAgentAuthorisationService: AgentAuthorisationService = mock[AgentAuthorisationService]
    val controller = new ManageCisController(cc, fakeIdentifierAction, mockCisService, mockAgentAuthorisationService)
  }
}
