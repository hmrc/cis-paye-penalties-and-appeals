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

package uk.gov.hmrc.cispayepenaltiesandappeals.utils

import uk.gov.hmrc.cispayepenaltiesandappeals.models.SubmitAppealRequest
import uk.gov.hmrc.cispayepenaltiesandappeals.xml.XmlEncoder

import java.time.Instant
import scala.xml.Elem

object ChrisSubmissionHelper:

  private val vendorId = "9998"
  private val vendorName = "vendorName"

  def toXml(
           submission: SubmitAppealRequest,
           credentialId: String,
           submitTimestamp: Instant
           ): Elem = {
    XmlEncoder.one("Envelope", namespace = Some("http://www.hmrc.gov.uk/iforms-channel/submission/envelope/request/1"))(
      XmlEncoder.one("Header")(
        XmlEncoder.one("Client")(
          XmlEncoder.one("Vendor")(
            XmlEncoder.field("ID")(vendorId) ++ XmlEncoder.field("Name")(vendorName)
          ) ++
            XmlEncoder.one("Product")(
              XmlEncoder.field("Name")("cis-penaltyappeal-i") ++ XmlEncoder.field("Version")("1")
            )
        ) ++
          XmlEncoder.one("Submitter")(
            XmlEncoder.field("UserType")("Other") ++
              XmlEncoder.field("CredentialID")(credentialId)
          ) ++
          // envelope XSD only allows "eng"; the return's MetaData carries the real language
          XmlEncoder.field("Language")("eng") ++
          XmlEncoder.field("DateCreated")(submitTimestamp)
      ) ++ XmlEncoder.one("Body")(pasReturn(submission))
    )
  }

  private def pasReturn(submission: SubmitAppealRequest): Elem = {
    XmlEncoder.one(
      label = "CISPenaltyAppeal",
      namespace = Some("http://www.hmrc.gov.uk/iforms-channel/cis-penalty-appeal/1")
    )(
      XmlEncoder.one(
        label = "Default",
        attributes = Seq(
          "UniqueID" -> submission.penaltyId.toString,
          "PenaltyType" -> submission.penaltyType
        )
      )(
        XmlEncoder.one("Appeal")(
          XmlEncoder.field("Appellant")(submission.appellantType) ++
            XmlEncoder.field("AppealReasonCode")(submission.reasonCode) ++
            XmlEncoder.optionalField("ExcuseDate")(submission.excuseEndDate) ++
            XmlEncoder.optionalField("AdditionalInformation")(submission.additionalInformation)
        )
      )
    )
}

