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
import org.mockito.Mockito.{verify, when}
import play.api.http.Status.*
import play.api.libs.json.Json
import play.api.mvc.Result
import play.api.test.Helpers.{contentAsJson, status}
import uk.gov.hmrc.auth.core.AffinityGroup
import uk.gov.hmrc.cispayepenaltiesandappeals.base.SpecBase
import uk.gov.hmrc.cispayepenaltiesandappeals.models.*
import uk.gov.hmrc.cispayepenaltiesandappeals.services.{CisService, SubmissionService}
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

  private trait BaseSetup {
    val mockSubmissionService: SubmissionService = mock[SubmissionService]
    val mockCisService: CisService = mock[CisService]
    val controller = new SubmissionController(cc, fakeIdentifierAction, mockSubmissionService)

    val expectedResponse = SubmitAppealResponse(
      acknowledgementReference = "58S41GNKDMEQDUZ",
      submissionTimestamp = "2011-05-13T15:53:36.496"
    )
  }
}
