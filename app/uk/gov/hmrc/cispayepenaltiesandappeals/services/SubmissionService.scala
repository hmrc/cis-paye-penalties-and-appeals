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

package uk.gov.hmrc.cispayepenaltiesandappeals.services

import uk.gov.hmrc.auth.core.AffinityGroup
import uk.gov.hmrc.auth.core.AffinityGroup.{Agent, Organisation}
import uk.gov.hmrc.cispayepenaltiesandappeals.connectors.{ChrisConnector, RdsDataCacheConnector}
import uk.gov.hmrc.cispayepenaltiesandappeals.models.*
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class SubmissionService @Inject()(
                            chrisConnector: ChrisConnector,
                            rdsDataCacheConnector: RdsDataCacheConnector,
                          )(implicit ec: ExecutionContext) {

  def submitCisAppeal(request: SubmitAppealRequest, affinityGroup: AffinityGroup, credentialId: String)
                     (implicit hc: HeaderCarrier): Future[SubmitAppealResponse] = {
    val userType = affinityGroup match {
      case Agent => "Agent"
      case Organisation => "Other"
    }
    
    chrisConnector
      .submitCisAppeal(request, userType, credentialId)
      .flatMap { chrisResponse =>
        rdsDataCacheConnector.createCisAppeal(CreateAppealRequest(request.penaltyId)).map(_ => toResult(chrisResponse))
      }
  }

  private def toResult(response: ChrisSubmissionResponse): SubmitAppealResponse =
    SubmitAppealResponse(response.acknowledgementReference, response.submissionTimestamp)
}
