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

package uk.gov.hmrc.cispayepenaltiesandappeals.models

import play.api.libs.json.{Json, OFormat, Reads, Writes}

import java.time.LocalDate
import scala.util.Try
import scala.xml.NodeSeq

case class SubmitAppealRequest(
                                penaltyType: String,
                                penaltyId: Long,
                                additionalInformation: Option[String],
                                reasonCode: String,
                                excuseEndDate: Option[LocalDate],
                                appellantType: String,
                                hmrcOfficeNumber: Option[String] = None,
                                schemeReferenceNumber: Option[String] = None
                              )

object SubmitAppealRequest {
  implicit val format: OFormat[SubmitAppealRequest] = Json.format[SubmitAppealRequest]
}

case class SubmitAppealResponse(
                                 acknowledgementReference: String,
                                 submissionTimestamp: String
                               )

object SubmitAppealResponse {
  implicit val format: OFormat[SubmitAppealResponse] = Json.format[SubmitAppealResponse]
}

final case class ChrisSubmissionResponse(
                                          acknowledgementReference: String,
                                          submissionTimestamp: String
                                        )

object ChrisSubmissionResponse {
  def fromXml(xml: NodeSeq): Try[ChrisSubmissionResponse] =
    for
      ackRef    <- Try((xml \ "Body" \ "Success" \ "AcknowledgmentReference").text.trim).filter(_.nonEmpty)
      timestamp <- Try((xml \ "Header" \ "ReceivedTimestamp").text.trim).filter(_.nonEmpty)
    yield ChrisSubmissionResponse(ackRef, timestamp)
}
