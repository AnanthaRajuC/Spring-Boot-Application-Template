/*
 * Version: 0.0.10
 * Description: A person is not a login account, so it has no password. The API used to store the value as sent.
 */

ALTER TABLE `example_person` DROP COLUMN `password`;
