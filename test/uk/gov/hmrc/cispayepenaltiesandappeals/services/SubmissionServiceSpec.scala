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

package uk.gov.hmrc.cispayepenaltiesandappeals.services

import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.*
import uk.gov.hmrc.auth.core.AffinityGroup
import uk.gov.hmrc.cispayepenaltiesandappeals.base.SpecBase
import uk.gov.hmrc.cispayepenaltiesandappeals.connectors.{ChrisConnector, RdsDataCacheConnector}
import uk.gov.hmrc.cispayepenaltiesandappeals.models.*
import uk.gov.hmrc.http.{HeaderCarrier, UpstreamErrorResponse}

import java.time.LocalDate
import scala.concurrent.Future

final class SubmissionServiceSpec extends SpecBase {

  "SubmissionService" - {

    "submitCisAppeal" - {

      def submitCisAppealRequest(penaltyId: Long = 10000001L) = SubmitAppealRequest(
        penaltyType = "C",
        penaltyId = penaltyId,
        additionalInformation = Some("Dog ate homework"),
        reasonCode = "18",
        excuseEndDate = Some(LocalDate.of(2025, 1, 1)),
        appellantType = "Contractor"
      )

      val chrisSubmissionResponse = ChrisSubmissionResponse(
        acknowledgementReference = "58S41GNKDMEQDUZ",
        submissionTimestamp = "2011-05-13T15:53:36.496"
      )

      val submitCisAppealResponse = SubmitAppealResponse(
        acknowledgementReference = "58S41GNKDMEQDUZ",
        submissionTimestamp = "2011-05-13T15:53:36.496"
      )

      def createCisAppealRequest(penaltyId: Long = 10000001L) = CreateAppealRequest(penaltyId = penaltyId)

      val createCisAppealResponse = CreateAppealResponse(created = true)

      val credentialId = "cred-1234567890"
      val userType = "Other"

      "must delegate to connector (happy path)" in new BaseSetup {
        when(chrisConnector.submitCisAppeal(eqTo(submitCisAppealRequest()), eqTo(userType), eqTo(credentialId))(any[HeaderCarrier]))
          .thenReturn(Future.successful(chrisSubmissionResponse))
        when(rdsConnector.createCisAppeal(eqTo(createCisAppealRequest()))(any[HeaderCarrier]))
          .thenReturn(Future.successful(createCisAppealResponse))

        val result: SubmitAppealResponse = service.submitCisAppeal(submitCisAppealRequest(), AffinityGroup.Organisation, credentialId).futureValue
        result mustBe submitCisAppealResponse

        verify(chrisConnector).submitCisAppeal(eqTo(submitCisAppealRequest()), eqTo(userType), eqTo(credentialId))(any[HeaderCarrier])
        verifyNoMoreInteractions(chrisConnector)
        verify(rdsConnector).createCisAppeal(eqTo(createCisAppealRequest()))(any[HeaderCarrier])
        verifyNoMoreInteractions(rdsConnector)
      }

      "must call connector exactly once per request" in new BaseSetup {
        when(chrisConnector.submitCisAppeal(eqTo(submitCisAppealRequest()), eqTo(userType), eqTo(credentialId))(any[HeaderCarrier]))
          .thenReturn(Future.successful(chrisSubmissionResponse))
        when(rdsConnector.createCisAppeal(eqTo(createCisAppealRequest()))(any[HeaderCarrier]))
          .thenReturn(Future.successful(createCisAppealResponse))

        service.submitCisAppeal(submitCisAppealRequest(), AffinityGroup.Organisation, credentialId).futureValue

        verify(chrisConnector, times(1)).submitCisAppeal(eqTo(submitCisAppealRequest()), eqTo(userType), eqTo(credentialId))(any[HeaderCarrier])
        verifyNoMoreInteractions(chrisConnector)
        verify(rdsConnector, times(1)).createCisAppeal(eqTo(createCisAppealRequest()))(any[HeaderCarrier])
        verifyNoMoreInteractions(rdsConnector)
      }

      "must handle consecutive requests independently" in new BaseSetup {
        val request1: SubmitAppealRequest = submitCisAppealRequest()
        val request2: SubmitAppealRequest = submitCisAppealRequest(100000002L)
        val request3: SubmitAppealRequest = submitCisAppealRequest(100000003L)

        val createRequest1: CreateAppealRequest = createCisAppealRequest()
        val createRequest2: CreateAppealRequest = createCisAppealRequest(penaltyId = 100000002L)
        val createRequest3: CreateAppealRequest = createCisAppealRequest(penaltyId = 100000003L)

        when(chrisConnector.submitCisAppeal(eqTo(request1), eqTo(userType), eqTo(credentialId))(any[HeaderCarrier]))
          .thenReturn(Future.successful(chrisSubmissionResponse))
        when(rdsConnector.createCisAppeal(eqTo(createRequest1))(any[HeaderCarrier]))
          .thenReturn(Future.successful(createCisAppealResponse))
        when(chrisConnector.submitCisAppeal(eqTo(request2), eqTo(userType), eqTo(credentialId))(any[HeaderCarrier]))
          .thenReturn(Future.successful(chrisSubmissionResponse))
        when(rdsConnector.createCisAppeal(eqTo(createRequest2))(any[HeaderCarrier]))
          .thenReturn(Future.successful(createCisAppealResponse))
        when(chrisConnector.submitCisAppeal(eqTo(request3), eqTo(userType), eqTo(credentialId))(any[HeaderCarrier]))
          .thenReturn(Future.successful(chrisSubmissionResponse))
        when(rdsConnector.createCisAppeal(eqTo(createRequest3))(any[HeaderCarrier]))
          .thenReturn(Future.successful(createCisAppealResponse))

        service.submitCisAppeal(request1, AffinityGroup.Organisation, credentialId).futureValue mustBe submitCisAppealResponse
        service.submitCisAppeal(request2, AffinityGroup.Organisation, credentialId).futureValue mustBe submitCisAppealResponse
        service.submitCisAppeal(request3, AffinityGroup.Organisation, credentialId).futureValue mustBe submitCisAppealResponse

        verify(chrisConnector, times(3)).submitCisAppeal(any[SubmitAppealRequest], any[String], any[String])(any[HeaderCarrier])
        verifyNoMoreInteractions(chrisConnector)
        verify(rdsConnector, times(3)).createCisAppeal(any[CreateAppealRequest])(any[HeaderCarrier])
        verifyNoMoreInteractions(rdsConnector)
      }

      "must propagate failures from Chris connector" in new BaseSetup {
        val boom = UpstreamErrorResponse("Service unavailable", 503)

        when(chrisConnector.submitCisAppeal(eqTo(submitCisAppealRequest()), eqTo(userType), eqTo(credentialId))(any[HeaderCarrier]))
          .thenReturn(Future.failed(boom))

        val ex: Throwable = service.submitCisAppeal(submitCisAppealRequest(), AffinityGroup.Organisation, credentialId).failed.futureValue
        ex mustBe boom

        verify(chrisConnector).submitCisAppeal(eqTo(submitCisAppealRequest()), eqTo(userType), eqTo(credentialId))(any[HeaderCarrier])
        verifyNoMoreInteractions(chrisConnector)
      }

      "must propagate failures from Rds connector" in new BaseSetup {
        val boom = UpstreamErrorResponse("Service unavailable", 503)

        when(chrisConnector.submitCisAppeal(eqTo(submitCisAppealRequest()), eqTo(userType), eqTo(credentialId))(any[HeaderCarrier]))
          .thenReturn(Future.successful(chrisSubmissionResponse))
        when(rdsConnector.createCisAppeal(eqTo(createCisAppealRequest()))(any[HeaderCarrier]))
          .thenReturn(Future.failed(boom))

        val ex: Throwable = service.submitCisAppeal(submitCisAppealRequest(), AffinityGroup.Organisation, credentialId).failed.futureValue
        ex mustBe boom

        verify(chrisConnector).submitCisAppeal(eqTo(submitCisAppealRequest()), eqTo(userType), eqTo(credentialId))(any[HeaderCarrier])
        verifyNoMoreInteractions(chrisConnector)
        verify(rdsConnector).createCisAppeal(eqTo(createCisAppealRequest()))(any[HeaderCarrier])
        verifyNoMoreInteractions(rdsConnector)
      }

      "must propagate Runtime failures from Chris connector" in new BaseSetup {
        val boom = new RuntimeException("Connection failed")

        when(chrisConnector.submitCisAppeal(eqTo(submitCisAppealRequest()), eqTo(userType), eqTo(credentialId))(any[HeaderCarrier]))
          .thenReturn(Future.failed(boom))

        val ex: Throwable = service.submitCisAppeal(submitCisAppealRequest(), AffinityGroup.Organisation, credentialId).failed.futureValue
        ex mustBe boom

        verify(chrisConnector).submitCisAppeal(eqTo(submitCisAppealRequest()), eqTo(userType), eqTo(credentialId))(any[HeaderCarrier])
        verifyNoMoreInteractions(chrisConnector)
      }

      "must propagate Runtime failures from Rds connector" in new BaseSetup {
        val boom = new RuntimeException("Connection failed")

        when(chrisConnector.submitCisAppeal(eqTo(submitCisAppealRequest()), eqTo(userType), eqTo(credentialId))(any[HeaderCarrier]))
          .thenReturn(Future.successful(chrisSubmissionResponse))
        when(rdsConnector.createCisAppeal(eqTo(createCisAppealRequest()))(any[HeaderCarrier]))
          .thenReturn(Future.failed(boom))

        val ex: Throwable = service.submitCisAppeal(submitCisAppealRequest(), AffinityGroup.Organisation, credentialId).failed.futureValue
        ex mustBe boom

        verify(chrisConnector).submitCisAppeal(eqTo(submitCisAppealRequest()), eqTo(userType), eqTo(credentialId))(any[HeaderCarrier])
        verifyNoMoreInteractions(chrisConnector)
        verify(rdsConnector).createCisAppeal(eqTo(createCisAppealRequest()))(any[HeaderCarrier])
        verifyNoMoreInteractions(rdsConnector)
      }
    }
  }

  private trait BaseSetup {
    val chrisConnector: ChrisConnector = mock[ChrisConnector]
    val rdsConnector: RdsDataCacheConnector = mock[RdsDataCacheConnector]
    val service = new SubmissionService(chrisConnector, rdsConnector)
    implicit val hc: HeaderCarrier = HeaderCarrier()
  }
}
