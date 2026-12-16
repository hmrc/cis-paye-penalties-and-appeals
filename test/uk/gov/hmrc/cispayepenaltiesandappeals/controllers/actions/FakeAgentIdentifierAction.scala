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

package uk.gov.hmrc.cispayepenaltiesandappeals.controllers.actions

import play.api.mvc.*
import uk.gov.hmrc.auth.core.AffinityGroup
import uk.gov.hmrc.cispayepenaltiesandappeals.models.auth.IdentifierRequest

import scala.concurrent.{ExecutionContext, Future}

/** An [[IdentifierAction]] that lets every request through as an agent with an activated IR-PAYE-AGENT. */
class FakeAgentIdentifierAction(bodyParsers: PlayBodyParsers,
                                irAgentId: String = "123456",
                                credentialId: String = "cred-1") extends IdentifierAction {

  override def invokeBlock[A](request: Request[A], block: IdentifierRequest[A] => Future[Result]): Future[Result] =
    block(IdentifierRequest(request, AffinityGroup.Agent, credentialId, Some(irAgentId)))

  override def parser: BodyParser[AnyContent] = bodyParsers.default

  override protected def executionContext: ExecutionContext = scala.concurrent.ExecutionContext.Implicits.global
}
