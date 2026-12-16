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
import play.api.http.Status.*
import play.api.libs.json.Json
import play.api.mvc.Result
import play.api.test.Helpers.{contentAsJson, status}
import uk.gov.hmrc.auth.core.AffinityGroup
import uk.gov.hmrc.cispayepenaltiesandappeals.base.SpecBase
import uk.gov.hmrc.cispayepenaltiesandappeals.controllers.actions.FakeAgentIdentifierAction
import uk.gov.hmrc.cispayepenaltiesandappeals.models.*
import uk.gov.hmrc.cispayepenaltiesandappeals.services.{AgentAuthorisationService, CisService, SubmissionService}
import uk.gov.hmrc.http.HeaderCarrier

import java.time.LocalDate
import scala.concurrent.Future

class SubmissionControllerSpec extends SpecBase {

  "SubmissionController" - {

    "POST /cis/appeal/submit (submitCisAppeal)" - {

      val testRequest = SubmitAppealRequest(
        penaltyType = "C",
        penaltyId = 10000001L,
        additionalInformation = Some("Dog ate homework"),
        reasonCode = "18",
        excuseEndDate = Some(LocalDate.of(2025, 1, 1)),
        appellantType = "Contractor"
      )

      "return OK with response when service returns successfully" in new BaseSetup {
        when(mockSubmissionService.submitCisAppeal(eqTo(testRequest), any[AffinityGroup], any[String])(any[HeaderCarrier]))
          .thenReturn(Future.successful(expectedResponse))

        val result: Future[Result] = controller.submitCisAppeal()(fakeRequest.withBody(Json.toJson(testRequest)))

        status(result) mustBe OK
        contentAsJson(result) mustBe Json.toJson(expectedResponse)
        verify(mockSubmissionService).submitCisAppeal(eqTo(testRequest), any[AffinityGroup], any[String])(any[HeaderCarrier])
      }

      "return BAD_REQUEST with message when given an invalid json body" in new BaseSetup {
        val result: Future[Result] = controller.submitCisAppeal()(fakeRequest.withBody(Json.obj("invalid" -> "data")))

        status(result) mustBe BAD_REQUEST
        (contentAsJson(result) \ "message").as[String] mustBe "Invalid payload"
        (contentAsJson(result) \ "errors").isDefined mustBe true
      }

      "return BAD_REQUEST when required fields are missing" in new BaseSetup {
        val result: Future[Result] = controller.submitCisAppeal()(fakeRequest.withBody(Json.obj()))

        status(result) mustBe BAD_REQUEST
        (contentAsJson(result) \ "message").as[String] mustBe "Invalid payload"
      }

      "return 500 Unexpected error on unknown exception" in new BaseSetup {
        when(mockSubmissionService.submitCisAppeal(any[SubmitAppealRequest], any[AffinityGroup], any[String])(any[HeaderCarrier]))
          .thenReturn(Future.failed(new RuntimeException("unexpected")))

        val result: Future[Result] = controller.submitCisAppeal()(fakeRequest.withBody(Json.toJson(testRequest)))

        status(result) mustBe INTERNAL_SERVER_ERROR
        (contentAsJson(result) \ "message").as[String] mustBe "Unexpected error"
      }
    }
  }

  "SubmissionController when called by an agent" - {

    val submission = SubmitAppealRequest(
      penaltyType = "C",
      penaltyId = 10000001L,
      additionalInformation = None,
      reasonCode = "18",
      excuseEndDate = None,
      appellantType = "Agent"
    )

    "return 400 and not submit when the agent does not name the client" in new AgentSetup {
      val result: Future[Result] = controller.submitCisAppeal()(fakeRequest.withBody(Json.toJson(submission)))

      status(result) mustBe BAD_REQUEST
      verifyNoInteractions(mockSubmissionService)
    }

    "return 403 and not submit when the agent does not act for the client" in new AgentSetup {
      when(mockAgentAuthorisationService.authoriseCisAgent(any[String], any[String], any[AgentAuthoriseRequest])(any[HeaderCarrier]))
        .thenReturn(Future.successful(AgentAuthorisationResult.NotAuthorised(AgentAuthorisationResult.NoClientRelationship)))

      val body = Json.toJson(submission.copy(hmrcOfficeNumber = Some("123"), schemeReferenceNumber = Some("AB456")))
      val result: Future[Result] = controller.submitCisAppeal()(fakeRequest.withBody(body))

      status(result) mustBe FORBIDDEN
      verifyNoInteractions(mockSubmissionService)
    }

    "submit when the agent acts for the client" in new AgentSetup {
      when(mockAgentAuthorisationService.authoriseCisAgent(eqTo("123456"), eqTo("cred-1"), eqTo(AgentAuthoriseRequest("123", "AB456")))(any[HeaderCarrier]))
        .thenReturn(Future.successful(AgentAuthorisationResult.Authorised))
      when(mockSubmissionService.submitCisAppeal(any[SubmitAppealRequest], any[AffinityGroup], any[String])(any[HeaderCarrier]))
        .thenReturn(Future.successful(SubmitAppealResponse("ack-ref", "2026-12-16T10:00:00")))

      val body = Json.toJson(submission.copy(hmrcOfficeNumber = Some("123"), schemeReferenceNumber = Some("AB456")))
      val result: Future[Result] = controller.submitCisAppeal()(fakeRequest.withBody(body))

      status(result) mustBe OK
      verify(mockSubmissionService).submitCisAppeal(any[SubmitAppealRequest], eqTo(AffinityGroup.Agent), eqTo("cred-1"))(any[HeaderCarrier])
    }
  }

  private trait AgentSetup {
    val mockSubmissionService: SubmissionService = mock[SubmissionService]
    val mockAgentAuthorisationService: AgentAuthorisationService = mock[AgentAuthorisationService]
    val controller = new SubmissionController(cc, new FakeAgentIdentifierAction(bodyParsers), mockSubmissionService, mockAgentAuthorisationService)
  }

  private trait BaseSetup {
    val mockSubmissionService: SubmissionService = mock[SubmissionService]
    val mockCisService: CisService = mock[CisService]
    val mockAgentAuthorisationService: AgentAuthorisationService = mock[AgentAuthorisationService]
    val controller = new SubmissionController(cc, fakeIdentifierAction, mockSubmissionService, mockAgentAuthorisationService)

    val expectedResponse = SubmitAppealResponse(
      acknowledgementReference = "58S41GNKDMEQDUZ",
      submissionTimestamp = "2011-05-13T15:53:36.496"
    )
  }
}
