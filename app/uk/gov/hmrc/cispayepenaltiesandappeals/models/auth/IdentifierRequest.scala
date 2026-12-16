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

package uk.gov.hmrc.cispayepenaltiesandappeals.models.auth

import play.api.mvc.{Request, WrappedRequest}
import uk.gov.hmrc.auth.core.AffinityGroup

/** Request wrapper produced by [[uk.gov.hmrc.cispayepenaltiesandappeals.controllers.actions.IdentifierAction]].
  *
  * @param irAgentId the `IRAgentReference` of the activated `IR-PAYE-AGENT` enrolment when the caller is an agent,
  *                  otherwise `None`. It comes from the auth token, never from the request body.
  */
case class IdentifierRequest[A](request: Request[A],
                                affinityGroup: AffinityGroup,
                                credentialId: String,
                                irAgentId: Option[String] = None) extends WrappedRequest[A](request) {

  def isAgent: Boolean = irAgentId.isDefined
}
