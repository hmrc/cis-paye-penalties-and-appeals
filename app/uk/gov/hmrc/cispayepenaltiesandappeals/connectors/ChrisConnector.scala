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

import play.api.Logging
import play.api.libs.ws.writeableOf_NodeSeq
import uk.gov.hmrc.cispayepenaltiesandappeals.config.AppConfig
import uk.gov.hmrc.cispayepenaltiesandappeals.models.*
import uk.gov.hmrc.cispayepenaltiesandappeals.models.ChrisSubmissionResponse.fromXml
import uk.gov.hmrc.cispayepenaltiesandappeals.utils.ChrisSubmissionHelper
import uk.gov.hmrc.cispayepenaltiesandappeals.xml.ChrisXmlValidator
import uk.gov.hmrc.http.*
import uk.gov.hmrc.http.HttpReads.Implicits.*
import uk.gov.hmrc.http.client.HttpClientV2

import java.time.Instant
import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}
import scala.util.Try
import scala.xml.{Elem, XML}

class ChrisConnector @Inject()(http: HttpClientV2,
                               appConfig: AppConfig,
                               xmlValidator: ChrisXmlValidator
                              )(implicit ec: ExecutionContext) extends Logging {
  
  private val returnForm = "cis-return-i"
  
  private val url = url"${appConfig.chrisBaseUrl}/iforms-channel/form/cis-penaltyappeal-i/version/1"
  
  def submitCisAppeal(submitAppealRequest: SubmitAppealRequest, userType: String, credentialId: String)(implicit hc: HeaderCarrier): Future[ChrisSubmissionResponse] = {
    Future.fromTry(
      Try(ChrisSubmissionHelper.toXml(submitAppealRequest, userType, credentialId, Instant.now()))
    ).flatMap { xmlPayload =>
      submit(
        returnForm,
        xmlPayload
      )
    }
  }

  private def submit(form: String, body: Elem)(implicit hc: HeaderCarrier): Future[ChrisSubmissionResponse] = {
    xmlValidator.validate(form, body) match {
      case Left(invalid) => Future.failed(invalid)
      case Right(_)      =>
        http.post(url)
          .withBody(body)
          .execute[ChrisSubmissionResponse]
          .recover {
            case e: UpstreamErrorResponse =>
              logger.error(s"[ChrisConnector][submitCisAppeal]: Upstream error - ${e.getMessage}")
              throw e
            case e: Throwable =>
              logger.error(s"[ChrisConnector][submitCisAppeal]: ${e.getMessage}")
              throw new RuntimeException(e.getMessage)
          }   
    }
  }

  private given HttpReads[ChrisSubmissionResponse] =
    HttpReads[Either[UpstreamErrorResponse, HttpResponse]].map {
      case Left(err) => throw err
      case Right(response) => fromXml(XML.loadString(response.body)).fold(e => throw e, identity)
    }
}
