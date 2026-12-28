import {
  EmptySerializersModule991ju6pz9b79 as EmptySerializersModule,
  Decoder23nde051s631g as Decoder,
  CompositeDecoder2tzm7wpwkr0og as CompositeDecoder,
  serializer1x79l67jvwntn as serializer,
  InlinePrimitiveDescriptor3i6ccn1a4fw94 as InlinePrimitiveDescriptor,
  MapSerializer11kmegt3g5c1g as MapSerializer,
  SerialDescriptor2pelqekb5ic3a as SerialDescriptor,
  KSerializerzf77vz1967fq as KSerializer,
  SEALED_getInstance15u0wl5f5h4qk as SEALED_getInstance,
  buildSerialDescriptor2873qmkp8r2ib as buildSerialDescriptor,
  STRING_getInstance2gbamclnmtzqa as STRING_getInstance,
  ListSerializer1hxuk9dx5n9du as ListSerializer,
  ENUM_getInstance3doea03ve3rgg as ENUM_getInstance,
  PrimitiveSerialDescriptor3egfp53lutxj2 as PrimitiveSerialDescriptor,
  get_isNullable36pbikm8xb7bz as get_isNullable,
  get_isInline5x26qrhi9qs6 as get_isInline,
  get_annotationshjxdbdcl8kmv as get_annotations,
  ElementMarker33ojvsajwmzts as ElementMarker,
  SerializationExceptioneqrdve3ts2n9 as SerializationException,
  SerializationException_init_$Init$2mbwpyyvgkydo as SerializationException_init_$Init$,
  CLASS_getInstance1ss90e870vddp as CLASS_getInstance,
  LIST_getInstance3iji3zetpdcxm as LIST_getInstance,
  AbstractDecoder35guh02ubh2hm as AbstractDecoder,
  AbstractPolymorphicSerializer1ccxwp48nfy58 as AbstractPolymorphicSerializer,
  DeserializationStrategy1z3z5pj9f7zc8 as DeserializationStrategy,
  findPolymorphicSerializer1nm87hvemahcj as findPolymorphicSerializer,
  MissingFieldException24tqif29emcmi as MissingFieldException,
  serializer3ikrxnm8b29d6 as serializer_0,
  serializer2lw83vwvpnyms as serializer_1,
  serializer36584sjyg5661 as serializer_2,
  serializer1q7c5q67ysppr as serializer_3,
  NamedValueDecoderzk26ztf92xbq as NamedValueDecoder,
  PolymorphicKindla9gurooefwb as PolymorphicKind,
  PrimitiveKindndgbuh6is7ze as PrimitiveKind,
  MAP_getInstance2l4ulrz8ljw5i as MAP_getInstance,
  jsonCachedSerialNameslxufy2gu43jt as jsonCachedSerialNames,
  getContextualDescriptor2n1gf3b895yb8 as getContextualDescriptor,
  CONTEXTUAL_getInstance40twmib99zqv as CONTEXTUAL_getInstance,
} from './kotlinx-serialization-kotlinx-serialization-core.mjs';
import {
  protoOf180f3jzyo7rfj as protoOf,
  initMetadataForObject1cxne3s9w65el as initMetadataForObject,
  VOID7hggqo3abtya as VOID,
  initMetadataForClassbxx6q50dy2s7 as initMetadataForClass,
  toString30pk9tzaqopn as toString,
  Unit_instance104q5opgivhr8 as Unit_instance,
  Enum3alwj03lh1n41 as Enum,
  initMetadataForInterface1egvbzx539z91 as initMetadataForInterface,
  initMetadataForCompanion1wyw17z38v6ac as initMetadataForCompanion,
  StringBuilder_init_$Create$2mwec1027v00x as StringBuilder_init_$Create$,
  _Char___init__impl__6a9atx281r2pd9o601g as _Char___init__impl__6a9atx,
  equals2au1ep9vhcato as equals,
  hashCodeq5arwsb9dgti as hashCode,
  joinToString1cxrrlmo0chqs as joinToString,
  THROW_CCE2g6jy02ryeudk as THROW_CCE,
  KtMap140uvy3s5zad8 as KtMap,
  KtList3hktaavzmj137 as KtList,
  numberRangeToNumber25vse2rgp6rs8 as numberRangeToNumber,
  ClosedRangehokgr73im9z3 as ClosedRange,
  isInterface3d6p8outrmvmk as isInterface,
  contains2c50nlxg7en7o as contains,
  toDoubleOrNullkxwozihadygj as toDoubleOrNull,
  toString1pkumu07cwy4m as toString_0,
  IllegalArgumentException_init_$Create$310sysrobvll9 as IllegalArgumentException_init_$Create$,
  getKClassFromExpression3vpejubogshaw as getKClassFromExpression,
  getBooleanHashCode1bbj3u6b3v0a7 as getBooleanHashCode,
  getStringHashCode26igk1bx568vk as getStringHashCode,
  NumberFormatException_init_$Create$kedeltz3bzwr as NumberFormatException_init_$Create$,
  toDouble1kn912gjoizjp as toDouble,
  StringCompanionObject_instance2odz3s3zbrixa as StringCompanionObject_instance,
  LinkedHashMap_init_$Create$1p3p95clvi93w as LinkedHashMap_init_$Create$,
  ArrayList_init_$Create$2qnngtk1et9r9 as ArrayList_init_$Create$,
  IllegalStateException_init_$Create$3ib9qa3pip8n4 as IllegalStateException_init_$Create$,
  lazy2hsh8ze7j6ikd as lazy,
  KProperty1ca4yb4wlo496 as KProperty1,
  getPropertyCallableRef1ajb9in178r5r as getPropertyCallableRef,
  captureStack1fzi4aczwc4hg as captureStack,
  charSequenceLength3278n89t01tmv as charSequenceLength,
  charSequenceSubSequence1iwpdba8s3jc7 as charSequenceSubSequence,
  coerceAtLeast2bkz8m9ik7hep as coerceAtLeast,
  coerceAtMost322komnqp70ag as coerceAtMost,
  singleOrNullrknfaxokm1sl as singleOrNull,
  emptyMapr06gerzljqtm as emptyMap,
  getValue48kllevslyh6 as getValue,
  copyOf2ng0t8oizk6it as copyOf,
  copyOf3rutauicler23 as copyOf_0,
  DeepRecursiveFunction3r49v8igsve1g as DeepRecursiveFunction,
  invoke246lvi6tzooz1 as invoke,
  CoroutineImpl2sn3kjnwmfr10 as CoroutineImpl,
  DeepRecursiveScope1pqaydvh4vdcu as DeepRecursiveScope,
  Unitkvevlwgzwiuc as Unit,
  get_COROUTINE_SUSPENDED3ujt3p13qm4iy as get_COROUTINE_SUSPENDED,
  initMetadataForLambda3af3he42mmnh as initMetadataForLambda,
  initMetadataForCoroutine1i7lbatuf5bnt as initMetadataForCoroutine,
  getKClass1s3j9wy1cofik as getKClass,
  ensureNotNull1e947j3ixpazm as ensureNotNull,
  substringBefore3n7kj60w69hju as substringBefore,
  removeSuffix3d61x5lsuvuho as removeSuffix,
  substringAfter1hku067gwr5ve as substringAfter,
  contains3ue2qo8xhmpf1 as contains_0,
  plus17rl43at52ays as plus,
  toLongw1zpgk99d84b as toLong,
  IllegalArgumentException2asla15b5jaob as IllegalArgumentException,
  isFinite1tx0gn65nl9tj as isFinite,
  isFinite2t9l5a275mxm6 as isFinite_0,
  charSequenceGet1vxk1y5n17t1z as charSequenceGet,
  toUInt21lx0mz8wkp7c as toUInt,
  _UInt___get_data__impl__f0vqqw9xdox7iecbly as _UInt___get_data__impl__f0vqqw,
  toULong266mnyksbttkw as toULong,
  _ULong___get_data__impl__fggpzb1jl4xe0gulani as _ULong___get_data__impl__fggpzb,
  toUByteh6p4wmqswkrs as toUByte,
  _UByte___get_data__impl__jof9qrfj1ch8mjizvj as _UByte___get_data__impl__jof9qr,
  toUShort7yqspfnhrot4 as toUShort,
  _UShort___get_data__impl__g02459z5yfs6z0kj0 as _UShort___get_data__impl__g0245,
  Companion_getInstance1z323tr26bmxd as Companion_getInstance,
  Companion_getInstance1poxudqc1ru3p as Companion_getInstance_0,
  Companion_getInstance374brtr06v94p as Companion_getInstance_1,
  Companion_getInstanceojp2cj59jqir as Companion_getInstance_2,
  setOf45ia9pnfhe90 as setOf,
  Char__toInt_impl_vasixd2xlaiz5u3itpv as Char__toInt_impl_vasixd,
  numberToChar93r9buh19yek as numberToChar,
  equals2v6cggk171b6e as equals_0,
  toString35i91qxh73cps as toString_1,
  toByte4i43936u611k as toByte,
  startsWith26w8qjqapeeq6 as startsWith,
  toShort36kaw0zjdq3ex as toShort,
  single29ec4rh52687r as single,
  Char19o2r8palgjof as Char,
  emptySetcxexqki71qfa as emptySet,
  plus1ogy4liedzq5j as plus_0,
  toInt2q8uldh7sc951 as toInt,
  toList3jhuyej2anx2q as toList,
  noWhenBranchMatchedException2a6r7ubxgky5j as noWhenBranchMatchedException,
  last1vo29oleiqj36 as last,
  removeLast3759euu1xvfa3 as removeLast,
  lastIndexOf2d52xhix5ymjr as lastIndexOf,
  Long2qws0ah9gnpki as Long,
  Char__minus_impl_a2frrhem8aw2sny2of as Char__minus_impl_a2frrh,
  numberToLong1a4cndvg6c52s as numberToLong,
  charArray2ujmm1qusno00 as charArray,
  indexOfwa4w6635jewi as indexOf,
  indexOf1xbs558u7wr52 as indexOf_0,
  HashMap_init_$Create$3k4af1a3fibv9 as HashMap_init_$Create$,
} from './kotlin-kotlin-stdlib.mjs';
//region block: imports
var imul = Math.imul;
//endregion
//region block: pre-declaration
initMetadataForClass(Json, 'Json');
initMetadataForObject(Default, 'Default', VOID, Json);
initMetadataForClass(JsonClassDiscriminator, 'JsonClassDiscriminator');
initMetadataForClass(JsonNames, 'JsonNames');
initMetadataForClass(JsonConfiguration, 'JsonConfiguration');
initMetadataForClass(ClassDiscriminatorMode, 'ClassDiscriminatorMode', VOID, Enum);
initMetadataForInterface(JsonDecoder, 'JsonDecoder', VOID, VOID, [Decoder, CompositeDecoder]);
initMetadataForCompanion(Companion);
initMetadataForClass(JsonElement, 'JsonElement', VOID, VOID, VOID, VOID, VOID, {0: JsonElementSerializer_getInstance});
initMetadataForClass(JsonObject, 'JsonObject', VOID, JsonElement, [JsonElement, KtMap], VOID, VOID, {0: JsonObjectSerializer_getInstance});
initMetadataForCompanion(Companion_0);
initMetadataForCompanion(Companion_1);
initMetadataForClass(JsonPrimitive, 'JsonPrimitive', VOID, JsonElement, VOID, VOID, VOID, {0: JsonPrimitiveSerializer_getInstance});
initMetadataForCompanion(Companion_2);
initMetadataForClass(JsonArray, 'JsonArray', VOID, JsonElement, [JsonElement, KtList], VOID, VOID, {0: JsonArraySerializer_getInstance});
initMetadataForObject(JsonNull, 'JsonNull', VOID, JsonPrimitive, VOID, VOID, VOID, {0: JsonNullSerializer_getInstance});
initMetadataForClass(JsonLiteral, 'JsonLiteral', VOID, JsonPrimitive);
initMetadataForClass(JsonObjectBuilder, 'JsonObjectBuilder');
initMetadataForClass(JsonArrayBuilder, 'JsonArrayBuilder');
initMetadataForObject(JsonObjectDescriptor, 'JsonObjectDescriptor', VOID, VOID, [SerialDescriptor]);
initMetadataForObject(JsonObjectSerializer, 'JsonObjectSerializer', VOID, VOID, [KSerializer]);
initMetadataForObject(JsonElementSerializer, 'JsonElementSerializer', VOID, VOID, [KSerializer]);
initMetadataForObject(JsonPrimitiveSerializer, 'JsonPrimitiveSerializer', VOID, VOID, [KSerializer]);
initMetadataForObject(JsonArrayDescriptor, 'JsonArrayDescriptor', VOID, VOID, [SerialDescriptor]);
initMetadataForObject(JsonArraySerializer, 'JsonArraySerializer', VOID, VOID, [KSerializer]);
initMetadataForObject(JsonNullSerializer, 'JsonNullSerializer', VOID, VOID, [KSerializer]);
initMetadataForObject(JsonLiteralSerializer, 'JsonLiteralSerializer', VOID, VOID, [KSerializer]);
initMetadataForClass(defer$1, VOID, VOID, VOID, [SerialDescriptor]);
initMetadataForClass(JsonElementMarker, 'JsonElementMarker');
initMetadataForClass(JsonException, 'JsonException', VOID, SerializationException);
initMetadataForClass(JsonDecodingException, 'JsonDecodingException', VOID, JsonException);
initMetadataForClass(JsonEncodingException, 'JsonEncodingException', VOID, JsonException);
initMetadataForObject(Tombstone, 'Tombstone');
initMetadataForClass(JsonPath, 'JsonPath', JsonPath);
initMetadataForLambda(JsonTreeReader$readDeepRecursive$slambda, CoroutineImpl, VOID, [2]);
initMetadataForCoroutine($readObjectCOROUTINE$0, CoroutineImpl);
initMetadataForClass(JsonTreeReader, 'JsonTreeReader', VOID, VOID, VOID, [0]);
initMetadataForClass(Key, 'Key', Key);
initMetadataForClass(DescriptorSchemaCache, 'DescriptorSchemaCache', DescriptorSchemaCache);
initMetadataForClass(DiscriminatorHolder, 'DiscriminatorHolder');
initMetadataForClass(StreamingJsonDecoder, 'StreamingJsonDecoder', VOID, AbstractDecoder, [JsonDecoder, AbstractDecoder]);
initMetadataForClass(JsonDecoderForUnsignedTypes, 'JsonDecoderForUnsignedTypes', VOID, AbstractDecoder);
initMetadataForClass(AbstractJsonTreeDecoder, 'AbstractJsonTreeDecoder', VOID, NamedValueDecoder, [NamedValueDecoder, JsonDecoder]);
initMetadataForClass(JsonTreeDecoder, 'JsonTreeDecoder', VOID, AbstractJsonTreeDecoder);
initMetadataForClass(JsonTreeListDecoder, 'JsonTreeListDecoder', VOID, AbstractJsonTreeDecoder);
initMetadataForClass(JsonPrimitiveDecoder, 'JsonPrimitiveDecoder', VOID, AbstractJsonTreeDecoder);
initMetadataForClass(JsonTreeMapDecoder, 'JsonTreeMapDecoder', VOID, JsonTreeDecoder);
initMetadataForClass(WriteMode, 'WriteMode', VOID, Enum);
initMetadataForClass(AbstractJsonLexer, 'AbstractJsonLexer');
initMetadataForObject(CharMappings, 'CharMappings');
initMetadataForClass(StringJsonLexer, 'StringJsonLexer', VOID, AbstractJsonLexer);
initMetadataForClass(StringJsonLexerWithComments, 'StringJsonLexerWithComments', VOID, StringJsonLexer);
//endregion
function Default() {
  Default_instance = this;
  Json.call(this, new JsonConfiguration(), EmptySerializersModule());
}
var Default_instance;
function Default_getInstance() {
  if (Default_instance == null)
    new Default();
  return Default_instance;
}
function Json(configuration, serializersModule) {
  Default_getInstance();
  this.qu_1 = configuration;
  this.ru_1 = serializersModule;
  this.su_1 = new DescriptorSchemaCache();
}
protoOf(Json).cl = function () {
  return this.ru_1;
};
protoOf(Json).tu = function (deserializer, string) {
  var lexer = StringJsonLexer_0(this, string);
  var input = new StreamingJsonDecoder(this, WriteMode_OBJ_getInstance(), lexer, deserializer.hi(), null);
  var result = input.ok(deserializer);
  lexer.hv();
  return result;
};
protoOf(Json).uu = function (string) {
  return this.tu(JsonElementSerializer_getInstance(), string);
};
function JsonClassDiscriminator() {
}
function JsonNames() {
}
function JsonConfiguration(encodeDefaults, ignoreUnknownKeys, isLenient, allowStructuredMapKeys, prettyPrint, explicitNulls, prettyPrintIndent, coerceInputValues, useArrayPolymorphism, classDiscriminator, allowSpecialFloatingPointValues, useAlternativeNames, namingStrategy, decodeEnumsCaseInsensitive, allowTrailingComma, allowComments, classDiscriminatorMode) {
  encodeDefaults = encodeDefaults === VOID ? false : encodeDefaults;
  ignoreUnknownKeys = ignoreUnknownKeys === VOID ? false : ignoreUnknownKeys;
  isLenient = isLenient === VOID ? false : isLenient;
  allowStructuredMapKeys = allowStructuredMapKeys === VOID ? false : allowStructuredMapKeys;
  prettyPrint = prettyPrint === VOID ? false : prettyPrint;
  explicitNulls = explicitNulls === VOID ? true : explicitNulls;
  prettyPrintIndent = prettyPrintIndent === VOID ? '    ' : prettyPrintIndent;
  coerceInputValues = coerceInputValues === VOID ? false : coerceInputValues;
  useArrayPolymorphism = useArrayPolymorphism === VOID ? false : useArrayPolymorphism;
  classDiscriminator = classDiscriminator === VOID ? 'type' : classDiscriminator;
  allowSpecialFloatingPointValues = allowSpecialFloatingPointValues === VOID ? false : allowSpecialFloatingPointValues;
  useAlternativeNames = useAlternativeNames === VOID ? true : useAlternativeNames;
  namingStrategy = namingStrategy === VOID ? null : namingStrategy;
  decodeEnumsCaseInsensitive = decodeEnumsCaseInsensitive === VOID ? false : decodeEnumsCaseInsensitive;
  allowTrailingComma = allowTrailingComma === VOID ? false : allowTrailingComma;
  allowComments = allowComments === VOID ? false : allowComments;
  classDiscriminatorMode = classDiscriminatorMode === VOID ? ClassDiscriminatorMode_POLYMORPHIC_getInstance() : classDiscriminatorMode;
  this.iv_1 = encodeDefaults;
  this.jv_1 = ignoreUnknownKeys;
  this.kv_1 = isLenient;
  this.lv_1 = allowStructuredMapKeys;
  this.mv_1 = prettyPrint;
  this.nv_1 = explicitNulls;
  this.ov_1 = prettyPrintIndent;
  this.pv_1 = coerceInputValues;
  this.qv_1 = useArrayPolymorphism;
  this.rv_1 = classDiscriminator;
  this.sv_1 = allowSpecialFloatingPointValues;
  this.tv_1 = useAlternativeNames;
  this.uv_1 = namingStrategy;
  this.vv_1 = decodeEnumsCaseInsensitive;
  this.wv_1 = allowTrailingComma;
  this.xv_1 = allowComments;
  this.yv_1 = classDiscriminatorMode;
}
protoOf(JsonConfiguration).toString = function () {
  return 'JsonConfiguration(encodeDefaults=' + this.iv_1 + ', ignoreUnknownKeys=' + this.jv_1 + ', isLenient=' + this.kv_1 + ', ' + ('allowStructuredMapKeys=' + this.lv_1 + ', prettyPrint=' + this.mv_1 + ', explicitNulls=' + this.nv_1 + ', ') + ("prettyPrintIndent='" + this.ov_1 + "', coerceInputValues=" + this.pv_1 + ', useArrayPolymorphism=' + this.qv_1 + ', ') + ("classDiscriminator='" + this.rv_1 + "', allowSpecialFloatingPointValues=" + this.sv_1 + ', ') + ('useAlternativeNames=' + this.tv_1 + ', namingStrategy=' + toString(this.uv_1) + ', decodeEnumsCaseInsensitive=' + this.vv_1 + ', ') + ('allowTrailingComma=' + this.wv_1 + ', allowComments=' + this.xv_1 + ', classDiscriminatorMode=' + this.yv_1.toString() + ')');
};
var ClassDiscriminatorMode_NONE_instance;
var ClassDiscriminatorMode_ALL_JSON_OBJECTS_instance;
var ClassDiscriminatorMode_POLYMORPHIC_instance;
var ClassDiscriminatorMode_entriesInitialized;
function ClassDiscriminatorMode_initEntries() {
  if (ClassDiscriminatorMode_entriesInitialized)
    return Unit_instance;
  ClassDiscriminatorMode_entriesInitialized = true;
  ClassDiscriminatorMode_NONE_instance = new ClassDiscriminatorMode('NONE', 0);
  ClassDiscriminatorMode_ALL_JSON_OBJECTS_instance = new ClassDiscriminatorMode('ALL_JSON_OBJECTS', 1);
  ClassDiscriminatorMode_POLYMORPHIC_instance = new ClassDiscriminatorMode('POLYMORPHIC', 2);
}
function ClassDiscriminatorMode(name, ordinal) {
  Enum.call(this, name, ordinal);
}
function ClassDiscriminatorMode_POLYMORPHIC_getInstance() {
  ClassDiscriminatorMode_initEntries();
  return ClassDiscriminatorMode_POLYMORPHIC_instance;
}
function JsonDecoder() {
}
var jsonUnquotedLiteralDescriptor;
function Companion() {
}
var Companion_instance;
function Companion_getInstance_3() {
  return Companion_instance;
}
function JsonObject$toString$lambda(_destruct__k2r9zo) {
  // Inline function 'kotlin.collections.component1' call
  var k = _destruct__k2r9zo.s1();
  // Inline function 'kotlin.collections.component2' call
  var v = _destruct__k2r9zo.t1();
  // Inline function 'kotlin.text.buildString' call
  // Inline function 'kotlin.apply' call
  var this_0 = StringBuilder_init_$Create$();
  printQuoted(this_0, k);
  this_0.p7(_Char___init__impl__6a9atx(58));
  this_0.n7(v);
  return this_0.toString();
}
function JsonObject(content) {
  JsonElement.call(this);
  this.bw_1 = content;
}
protoOf(JsonObject).equals = function (other) {
  return equals(this.bw_1, other);
};
protoOf(JsonObject).hashCode = function () {
  return hashCode(this.bw_1);
};
protoOf(JsonObject).toString = function () {
  var tmp = this.bw_1.z1();
  return joinToString(tmp, ',', '{', '}', VOID, VOID, JsonObject$toString$lambda);
};
protoOf(JsonObject).cw = function (key) {
  return this.bw_1.u1(key);
};
protoOf(JsonObject).u1 = function (key) {
  if (!(!(key == null) ? typeof key === 'string' : false))
    return false;
  return this.cw((!(key == null) ? typeof key === 'string' : false) ? key : THROW_CCE());
};
protoOf(JsonObject).ob = function (key) {
  return this.bw_1.w1(key);
};
protoOf(JsonObject).w1 = function (key) {
  if (!(!(key == null) ? typeof key === 'string' : false))
    return null;
  return this.ob((!(key == null) ? typeof key === 'string' : false) ? key : THROW_CCE());
};
protoOf(JsonObject).o = function () {
  return this.bw_1.o();
};
protoOf(JsonObject).z1 = function () {
  return this.bw_1.z1();
};
protoOf(JsonObject).x1 = function () {
  return this.bw_1.x1();
};
protoOf(JsonObject).i = function () {
  return this.bw_1.i();
};
protoOf(JsonObject).y1 = function () {
  return this.bw_1.y1();
};
function Companion_0() {
}
var Companion_instance_0;
function Companion_getInstance_4() {
  return Companion_instance_0;
}
function JsonElement() {
}
function Companion_1() {
}
var Companion_instance_1;
function Companion_getInstance_5() {
  return Companion_instance_1;
}
function JsonPrimitive() {
  JsonElement.call(this);
}
protoOf(JsonPrimitive).toString = function () {
  return this.ew();
};
function Companion_2() {
}
var Companion_instance_2;
function Companion_getInstance_6() {
  return Companion_instance_2;
}
function JsonArray(content) {
  JsonElement.call(this);
  this.fw_1 = content;
}
protoOf(JsonArray).equals = function (other) {
  return equals(this.fw_1, other);
};
protoOf(JsonArray).hashCode = function () {
  return hashCode(this.fw_1);
};
protoOf(JsonArray).toString = function () {
  return joinToString(this.fw_1, ',', '[', ']');
};
protoOf(JsonArray).gw = function (element) {
  return this.fw_1.p(element);
};
protoOf(JsonArray).p = function (element) {
  if (!(element instanceof JsonElement))
    return false;
  return this.gw(element instanceof JsonElement ? element : THROW_CCE());
};
protoOf(JsonArray).j = function (index) {
  return this.fw_1.j(index);
};
protoOf(JsonArray).hw = function (element) {
  return this.fw_1.q(element);
};
protoOf(JsonArray).q = function (element) {
  if (!(element instanceof JsonElement))
    return -1;
  return this.hw(element instanceof JsonElement ? element : THROW_CCE());
};
protoOf(JsonArray).o = function () {
  return this.fw_1.o();
};
protoOf(JsonArray).f = function () {
  return this.fw_1.f();
};
protoOf(JsonArray).i = function () {
  return this.fw_1.i();
};
function get_intOrNull(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  // Inline function 'kotlinx.serialization.json.mapExceptionsToNull' call
  var tmp;
  try {
    tmp = (new StringJsonLexer(_this__u8e3s4.ew())).iw();
  } catch ($p) {
    var tmp_0;
    if ($p instanceof JsonDecodingException) {
      var e = $p;
      tmp_0 = null;
    } else {
      throw $p;
    }
    tmp = tmp_0;
  }
  var tmp0_elvis_lhs = tmp;
  var tmp_1;
  if (tmp0_elvis_lhs == null) {
    return null;
  } else {
    tmp_1 = tmp0_elvis_lhs;
  }
  var result = tmp_1;
  // Inline function 'kotlin.ranges.contains' call
  var this_0 = numberRangeToNumber(-2147483648, 2147483647);
  if (!contains(isInterface(this_0, ClosedRange) ? this_0 : THROW_CCE(), result))
    return null;
  return result.b1();
}
function JsonPrimitive_0(value) {
  _init_properties_JsonElement_kt__7cbdc2();
  if (value == null)
    return JsonNull_getInstance();
  return new JsonLiteral(value, true);
}
function JsonPrimitive_1(value) {
  _init_properties_JsonElement_kt__7cbdc2();
  if (value == null)
    return JsonNull_getInstance();
  return new JsonLiteral(value, false);
}
function get_doubleOrNull(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  return toDoubleOrNull(_this__u8e3s4.ew());
}
function get_booleanOrNull(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  return toBooleanStrictOrNull(_this__u8e3s4.ew());
}
function get_jsonObject(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  var tmp0_elvis_lhs = _this__u8e3s4 instanceof JsonObject ? _this__u8e3s4 : null;
  var tmp;
  if (tmp0_elvis_lhs == null) {
    error(_this__u8e3s4, 'JsonObject');
  } else {
    tmp = tmp0_elvis_lhs;
  }
  return tmp;
}
function JsonNull() {
  JsonNull_instance = this;
  JsonPrimitive.call(this);
  this.jw_1 = 'null';
}
protoOf(JsonNull).dw = function () {
  return false;
};
protoOf(JsonNull).ew = function () {
  return this.jw_1;
};
var JsonNull_instance;
function JsonNull_getInstance() {
  if (JsonNull_instance == null)
    new JsonNull();
  return JsonNull_instance;
}
function JsonLiteral(body, isString, coerceToInlineType) {
  coerceToInlineType = coerceToInlineType === VOID ? null : coerceToInlineType;
  JsonPrimitive.call(this);
  this.kw_1 = isString;
  this.lw_1 = coerceToInlineType;
  this.mw_1 = toString_0(body);
  if (!(this.lw_1 == null)) {
    // Inline function 'kotlin.require' call
    // Inline function 'kotlin.require' call
    if (!this.lw_1.si()) {
      var message = 'Failed requirement.';
      throw IllegalArgumentException_init_$Create$(toString_0(message));
    }
  }
}
protoOf(JsonLiteral).dw = function () {
  return this.kw_1;
};
protoOf(JsonLiteral).ew = function () {
  return this.mw_1;
};
protoOf(JsonLiteral).toString = function () {
  var tmp;
  if (this.kw_1) {
    // Inline function 'kotlin.text.buildString' call
    // Inline function 'kotlin.apply' call
    var this_0 = StringBuilder_init_$Create$();
    printQuoted(this_0, this.mw_1);
    tmp = this_0.toString();
  } else {
    tmp = this.mw_1;
  }
  return tmp;
};
protoOf(JsonLiteral).equals = function (other) {
  if (this === other)
    return true;
  if (other == null || !getKClassFromExpression(this).equals(getKClassFromExpression(other)))
    return false;
  if (!(other instanceof JsonLiteral))
    THROW_CCE();
  if (!(this.kw_1 === other.kw_1))
    return false;
  if (!(this.mw_1 === other.mw_1))
    return false;
  return true;
};
protoOf(JsonLiteral).hashCode = function () {
  var result = getBooleanHashCode(this.kw_1);
  result = imul(31, result) + getStringHashCode(this.mw_1) | 0;
  return result;
};
function error(_this__u8e3s4, element) {
  _init_properties_JsonElement_kt__7cbdc2();
  throw IllegalArgumentException_init_$Create$('Element ' + toString_0(getKClassFromExpression(_this__u8e3s4)) + ' is not a ' + element);
}
function JsonPrimitive_2(value) {
  _init_properties_JsonElement_kt__7cbdc2();
  if (value == null)
    return JsonNull_getInstance();
  return new JsonLiteral(value, false);
}
function get_int(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  // Inline function 'kotlinx.serialization.json.mapExceptions' call
  var tmp;
  try {
    tmp = (new StringJsonLexer(_this__u8e3s4.ew())).iw();
  } catch ($p) {
    var tmp_0;
    if ($p instanceof JsonDecodingException) {
      var e = $p;
      throw NumberFormatException_init_$Create$(e.message);
    } else {
      throw $p;
    }
  }
  var result = tmp;
  // Inline function 'kotlin.ranges.contains' call
  var this_0 = numberRangeToNumber(-2147483648, 2147483647);
  if (!contains(isInterface(this_0, ClosedRange) ? this_0 : THROW_CCE(), result))
    throw NumberFormatException_init_$Create$(_this__u8e3s4.ew() + ' is not an Int');
  return result.b1();
}
function get_long(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  // Inline function 'kotlinx.serialization.json.mapExceptions' call
  var tmp;
  try {
    tmp = (new StringJsonLexer(_this__u8e3s4.ew())).iw();
  } catch ($p) {
    var tmp_0;
    if ($p instanceof JsonDecodingException) {
      var e = $p;
      throw NumberFormatException_init_$Create$(e.message);
    } else {
      throw $p;
    }
  }
  return tmp;
}
function get_float(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  // Inline function 'kotlin.text.toFloat' call
  var this_0 = _this__u8e3s4.ew();
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return toDouble(this_0);
}
function get_double(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  return toDouble(_this__u8e3s4.ew());
}
function get_contentOrNull(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  var tmp;
  if (_this__u8e3s4 instanceof JsonNull) {
    tmp = null;
  } else {
    tmp = _this__u8e3s4.ew();
  }
  return tmp;
}
function get_jsonPrimitive(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  var tmp0_elvis_lhs = _this__u8e3s4 instanceof JsonPrimitive ? _this__u8e3s4 : null;
  var tmp;
  if (tmp0_elvis_lhs == null) {
    error(_this__u8e3s4, 'JsonPrimitive');
  } else {
    tmp = tmp0_elvis_lhs;
  }
  return tmp;
}
var properties_initialized_JsonElement_kt_abxy8s;
function _init_properties_JsonElement_kt__7cbdc2() {
  if (!properties_initialized_JsonElement_kt_abxy8s) {
    properties_initialized_JsonElement_kt_abxy8s = true;
    jsonUnquotedLiteralDescriptor = InlinePrimitiveDescriptor('kotlinx.serialization.json.JsonUnquotedLiteral', serializer(StringCompanionObject_instance));
  }
}
function JsonObjectBuilder() {
  var tmp = this;
  // Inline function 'kotlin.collections.linkedMapOf' call
  tmp.nw_1 = LinkedHashMap_init_$Create$();
}
protoOf(JsonObjectBuilder).ow = function (key, element) {
  return this.nw_1.a2(key, element);
};
protoOf(JsonObjectBuilder).pw = function () {
  return new JsonObject(this.nw_1);
};
function put(_this__u8e3s4, key, value) {
  return _this__u8e3s4.ow(key, JsonPrimitive_0(value));
}
function putJsonArray(_this__u8e3s4, key, builderAction) {
  // Inline function 'kotlinx.serialization.json.buildJsonArray' call
  var builder = new JsonArrayBuilder();
  builderAction(builder);
  var tmp$ret$0 = builder.pw();
  return _this__u8e3s4.ow(key, tmp$ret$0);
}
function JsonArrayBuilder() {
  var tmp = this;
  // Inline function 'kotlin.collections.mutableListOf' call
  tmp.qw_1 = ArrayList_init_$Create$();
}
protoOf(JsonArrayBuilder).rw = function (element) {
  // Inline function 'kotlin.collections.plusAssign' call
  this.qw_1.d(element);
  return true;
};
protoOf(JsonArrayBuilder).pw = function () {
  return new JsonArray(this.qw_1);
};
function put_0(_this__u8e3s4, key, value) {
  return _this__u8e3s4.ow(key, JsonPrimitive_1(value));
}
function add(_this__u8e3s4, value) {
  return _this__u8e3s4.rw(JsonPrimitive_0(value));
}
function put_1(_this__u8e3s4, key, value) {
  return _this__u8e3s4.ow(key, JsonPrimitive_2(value));
}
function JsonObjectDescriptor() {
  JsonObjectDescriptor_instance = this;
  this.sw_1 = MapSerializer(serializer(StringCompanionObject_instance), JsonElementSerializer_getInstance()).hi();
  this.tw_1 = 'kotlinx.serialization.json.JsonObject';
}
protoOf(JsonObjectDescriptor).pi = function () {
  return this.tw_1;
};
protoOf(JsonObjectDescriptor).vi = function (index) {
  return this.sw_1.vi(index);
};
protoOf(JsonObjectDescriptor).wi = function (name) {
  return this.sw_1.wi(name);
};
protoOf(JsonObjectDescriptor).xi = function (index) {
  return this.sw_1.xi(index);
};
protoOf(JsonObjectDescriptor).yi = function (index) {
  return this.sw_1.yi(index);
};
protoOf(JsonObjectDescriptor).zi = function (index) {
  return this.sw_1.zi(index);
};
protoOf(JsonObjectDescriptor).qi = function () {
  return this.sw_1.qi();
};
protoOf(JsonObjectDescriptor).ri = function () {
  return this.sw_1.ri();
};
protoOf(JsonObjectDescriptor).si = function () {
  return this.sw_1.si();
};
protoOf(JsonObjectDescriptor).ti = function () {
  return this.sw_1.ti();
};
protoOf(JsonObjectDescriptor).ui = function () {
  return this.sw_1.ui();
};
var JsonObjectDescriptor_instance;
function JsonObjectDescriptor_getInstance() {
  if (JsonObjectDescriptor_instance == null)
    new JsonObjectDescriptor();
  return JsonObjectDescriptor_instance;
}
function JsonObjectSerializer() {
  JsonObjectSerializer_instance = this;
  this.uw_1 = JsonObjectDescriptor_getInstance();
}
protoOf(JsonObjectSerializer).hi = function () {
  return this.uw_1;
};
protoOf(JsonObjectSerializer).ii = function (decoder) {
  verify(decoder);
  return new JsonObject(MapSerializer(serializer(StringCompanionObject_instance), JsonElementSerializer_getInstance()).ii(decoder));
};
var JsonObjectSerializer_instance;
function JsonObjectSerializer_getInstance() {
  if (JsonObjectSerializer_instance == null)
    new JsonObjectSerializer();
  return JsonObjectSerializer_instance;
}
function JsonElementSerializer$descriptor$lambda($this$buildSerialDescriptor) {
  $this$buildSerialDescriptor.mj('JsonPrimitive', defer(JsonElementSerializer$descriptor$lambda$lambda));
  $this$buildSerialDescriptor.mj('JsonNull', defer(JsonElementSerializer$descriptor$lambda$lambda_0));
  $this$buildSerialDescriptor.mj('JsonLiteral', defer(JsonElementSerializer$descriptor$lambda$lambda_1));
  $this$buildSerialDescriptor.mj('JsonObject', defer(JsonElementSerializer$descriptor$lambda$lambda_2));
  $this$buildSerialDescriptor.mj('JsonArray', defer(JsonElementSerializer$descriptor$lambda$lambda_3));
  return Unit_instance;
}
function JsonElementSerializer$descriptor$lambda$lambda() {
  return JsonPrimitiveSerializer_getInstance().vw_1;
}
function JsonElementSerializer$descriptor$lambda$lambda_0() {
  return JsonNullSerializer_getInstance().ww_1;
}
function JsonElementSerializer$descriptor$lambda$lambda_1() {
  return JsonLiteralSerializer_getInstance().xw_1;
}
function JsonElementSerializer$descriptor$lambda$lambda_2() {
  return JsonObjectSerializer_getInstance().uw_1;
}
function JsonElementSerializer$descriptor$lambda$lambda_3() {
  return JsonArraySerializer_getInstance().yw_1;
}
function JsonElementSerializer() {
  JsonElementSerializer_instance = this;
  var tmp = this;
  var tmp_0 = SEALED_getInstance();
  tmp.zw_1 = buildSerialDescriptor('kotlinx.serialization.json.JsonElement', tmp_0, [], JsonElementSerializer$descriptor$lambda);
}
protoOf(JsonElementSerializer).hi = function () {
  return this.zw_1;
};
protoOf(JsonElementSerializer).ii = function (decoder) {
  var input = asJsonDecoder(decoder);
  return input.aw();
};
var JsonElementSerializer_instance;
function JsonElementSerializer_getInstance() {
  if (JsonElementSerializer_instance == null)
    new JsonElementSerializer();
  return JsonElementSerializer_instance;
}
function JsonPrimitiveSerializer() {
  JsonPrimitiveSerializer_instance = this;
  this.vw_1 = buildSerialDescriptor('kotlinx.serialization.json.JsonPrimitive', STRING_getInstance(), []);
}
protoOf(JsonPrimitiveSerializer).hi = function () {
  return this.vw_1;
};
protoOf(JsonPrimitiveSerializer).ii = function (decoder) {
  var result = asJsonDecoder(decoder).aw();
  if (!(result instanceof JsonPrimitive))
    throw JsonDecodingException_0(-1, 'Unexpected JSON element, expected JsonPrimitive, had ' + toString_0(getKClassFromExpression(result)), toString_0(result));
  return result;
};
var JsonPrimitiveSerializer_instance;
function JsonPrimitiveSerializer_getInstance() {
  if (JsonPrimitiveSerializer_instance == null)
    new JsonPrimitiveSerializer();
  return JsonPrimitiveSerializer_instance;
}
function JsonArrayDescriptor() {
  JsonArrayDescriptor_instance = this;
  this.ax_1 = ListSerializer(JsonElementSerializer_getInstance()).hi();
  this.bx_1 = 'kotlinx.serialization.json.JsonArray';
}
protoOf(JsonArrayDescriptor).pi = function () {
  return this.bx_1;
};
protoOf(JsonArrayDescriptor).vi = function (index) {
  return this.ax_1.vi(index);
};
protoOf(JsonArrayDescriptor).wi = function (name) {
  return this.ax_1.wi(name);
};
protoOf(JsonArrayDescriptor).xi = function (index) {
  return this.ax_1.xi(index);
};
protoOf(JsonArrayDescriptor).yi = function (index) {
  return this.ax_1.yi(index);
};
protoOf(JsonArrayDescriptor).zi = function (index) {
  return this.ax_1.zi(index);
};
protoOf(JsonArrayDescriptor).qi = function () {
  return this.ax_1.qi();
};
protoOf(JsonArrayDescriptor).ri = function () {
  return this.ax_1.ri();
};
protoOf(JsonArrayDescriptor).si = function () {
  return this.ax_1.si();
};
protoOf(JsonArrayDescriptor).ti = function () {
  return this.ax_1.ti();
};
protoOf(JsonArrayDescriptor).ui = function () {
  return this.ax_1.ui();
};
var JsonArrayDescriptor_instance;
function JsonArrayDescriptor_getInstance() {
  if (JsonArrayDescriptor_instance == null)
    new JsonArrayDescriptor();
  return JsonArrayDescriptor_instance;
}
function JsonArraySerializer() {
  JsonArraySerializer_instance = this;
  this.yw_1 = JsonArrayDescriptor_getInstance();
}
protoOf(JsonArraySerializer).hi = function () {
  return this.yw_1;
};
protoOf(JsonArraySerializer).ii = function (decoder) {
  verify(decoder);
  return new JsonArray(ListSerializer(JsonElementSerializer_getInstance()).ii(decoder));
};
var JsonArraySerializer_instance;
function JsonArraySerializer_getInstance() {
  if (JsonArraySerializer_instance == null)
    new JsonArraySerializer();
  return JsonArraySerializer_instance;
}
function JsonNullSerializer() {
  JsonNullSerializer_instance = this;
  this.ww_1 = buildSerialDescriptor('kotlinx.serialization.json.JsonNull', ENUM_getInstance(), []);
}
protoOf(JsonNullSerializer).hi = function () {
  return this.ww_1;
};
protoOf(JsonNullSerializer).ii = function (decoder) {
  verify(decoder);
  if (decoder.bk()) {
    throw new JsonDecodingException("Expected 'null' literal");
  }
  decoder.ck();
  return JsonNull_getInstance();
};
var JsonNullSerializer_instance;
function JsonNullSerializer_getInstance() {
  if (JsonNullSerializer_instance == null)
    new JsonNullSerializer();
  return JsonNullSerializer_instance;
}
function verify(decoder) {
  asJsonDecoder(decoder);
}
function defer(deferred) {
  return new defer$1(deferred);
}
function JsonLiteralSerializer() {
  JsonLiteralSerializer_instance = this;
  this.xw_1 = PrimitiveSerialDescriptor('kotlinx.serialization.json.JsonLiteral', STRING_getInstance());
}
protoOf(JsonLiteralSerializer).hi = function () {
  return this.xw_1;
};
protoOf(JsonLiteralSerializer).ii = function (decoder) {
  var result = asJsonDecoder(decoder).aw();
  if (!(result instanceof JsonLiteral))
    throw JsonDecodingException_0(-1, 'Unexpected JSON element, expected JsonLiteral, had ' + toString_0(getKClassFromExpression(result)), toString_0(result));
  return result;
};
var JsonLiteralSerializer_instance;
function JsonLiteralSerializer_getInstance() {
  if (JsonLiteralSerializer_instance == null)
    new JsonLiteralSerializer();
  return JsonLiteralSerializer_instance;
}
function asJsonDecoder(_this__u8e3s4) {
  var tmp0_elvis_lhs = isInterface(_this__u8e3s4, JsonDecoder) ? _this__u8e3s4 : null;
  var tmp;
  if (tmp0_elvis_lhs == null) {
    throw IllegalStateException_init_$Create$('This serializer can be used only with Json format.' + ('Expected Decoder to be JsonDecoder, got ' + toString_0(getKClassFromExpression(_this__u8e3s4))));
  } else {
    tmp = tmp0_elvis_lhs;
  }
  return tmp;
}
function _get_original__l7ku1m($this) {
  var tmp0 = $this.cx_1;
  // Inline function 'kotlin.getValue' call
  original$factory();
  return tmp0.t1();
}
function defer$1($deferred) {
  this.cx_1 = lazy($deferred);
}
protoOf(defer$1).pi = function () {
  return _get_original__l7ku1m(this).pi();
};
protoOf(defer$1).qi = function () {
  return _get_original__l7ku1m(this).qi();
};
protoOf(defer$1).ti = function () {
  return _get_original__l7ku1m(this).ti();
};
protoOf(defer$1).vi = function (index) {
  return _get_original__l7ku1m(this).vi(index);
};
protoOf(defer$1).wi = function (name) {
  return _get_original__l7ku1m(this).wi(name);
};
protoOf(defer$1).xi = function (index) {
  return _get_original__l7ku1m(this).xi(index);
};
protoOf(defer$1).yi = function (index) {
  return _get_original__l7ku1m(this).yi(index);
};
protoOf(defer$1).zi = function (index) {
  return _get_original__l7ku1m(this).zi(index);
};
function original$factory() {
  return getPropertyCallableRef('original', 1, KProperty1, function (receiver) {
    return _get_original__l7ku1m(receiver);
  }, null);
}
function readIfAbsent($this, descriptor, index) {
  $this.ex_1 = (!descriptor.zi(index) && descriptor.yi(index).ri());
  return $this.ex_1;
}
function JsonElementMarker$readIfAbsent$ref($boundThis) {
  var l = function (p0, p1) {
    return readIfAbsent($boundThis, p0, p1);
  };
  l.callableName = 'readIfAbsent';
  return l;
}
function JsonElementMarker(descriptor) {
  var tmp = this;
  tmp.dx_1 = new ElementMarker(descriptor, JsonElementMarker$readIfAbsent$ref(this));
  this.ex_1 = false;
}
protoOf(JsonElementMarker).fx = function (index) {
  this.dx_1.qn(index);
};
protoOf(JsonElementMarker).gx = function () {
  return this.dx_1.rn();
};
function JsonDecodingException(message) {
  JsonException.call(this, message);
  captureStack(this, JsonDecodingException);
}
function JsonDecodingException_0(offset, message, input) {
  return JsonDecodingException_1(offset, message + '\nJSON input: ' + toString_0(minify(input, offset)));
}
function JsonException(message) {
  SerializationException_init_$Init$(message, this);
  captureStack(this, JsonException);
}
function JsonDecodingException_1(offset, message) {
  return new JsonDecodingException(offset >= 0 ? 'Unexpected JSON token at offset ' + offset + ': ' + message : message);
}
function minify(_this__u8e3s4, offset) {
  offset = offset === VOID ? -1 : offset;
  if (charSequenceLength(_this__u8e3s4) < 200)
    return _this__u8e3s4;
  if (offset === -1) {
    var start = charSequenceLength(_this__u8e3s4) - 60 | 0;
    if (start <= 0)
      return _this__u8e3s4;
    // Inline function 'kotlin.text.substring' call
    var endIndex = charSequenceLength(_this__u8e3s4);
    return '.....' + toString_0(charSequenceSubSequence(_this__u8e3s4, start, endIndex));
  }
  var start_0 = offset - 30 | 0;
  var end = offset + 30 | 0;
  var prefix = start_0 <= 0 ? '' : '.....';
  var suffix = end >= charSequenceLength(_this__u8e3s4) ? '' : '.....';
  var tmp4 = coerceAtLeast(start_0, 0);
  // Inline function 'kotlin.text.substring' call
  var endIndex_0 = coerceAtMost(end, charSequenceLength(_this__u8e3s4));
  return prefix + toString_0(charSequenceSubSequence(_this__u8e3s4, tmp4, endIndex_0)) + suffix;
}
function invalidTrailingComma(_this__u8e3s4, entity) {
  entity = entity === VOID ? 'object' : entity;
  _this__u8e3s4.hx('Trailing comma before the end of JSON ' + entity, _this__u8e3s4.dv_1 - 1 | 0, "Trailing commas are non-complaint JSON and not allowed by default. Use 'allowTrailingCommas = true' in 'Json {}' builder to support them.");
}
function throwInvalidFloatingPointDecoded(_this__u8e3s4, result) {
  _this__u8e3s4.ix('Unexpected special floating-point value ' + toString_0(result) + '. By default, ' + 'non-finite floating point values are prohibited because they do not conform JSON specification', VOID, "It is possible to deserialize them using 'JsonBuilder.allowSpecialFloatingPointValues = true'");
}
function JsonEncodingException(message) {
  JsonException.call(this, message);
  captureStack(this, JsonEncodingException);
}
function InvalidKeyKindException(keyDescriptor) {
  return new JsonEncodingException("Value of type '" + keyDescriptor.pi() + "' can't be used in JSON as a key in the map. " + ("It should have either primitive or enum kind, but its kind is '" + keyDescriptor.qi().toString() + "'.\n") + "Use 'allowStructuredMapKeys = true' in 'Json {}' builder to convert such maps to [key1, value1, key2, value2,...] arrays.");
}
function InvalidFloatingPointDecoded(value, key, output) {
  return JsonDecodingException_1(-1, unexpectedFpErrorMessage(value, key, output));
}
function UnknownKeyException(key, input) {
  return JsonDecodingException_1(-1, "Encountered an unknown key '" + key + "'.\n" + "Use 'ignoreUnknownKeys = true' in 'Json {}' builder to ignore unknown keys.\n" + ('Current input: ' + toString_0(minify(input))));
}
function unexpectedFpErrorMessage(value, key, output) {
  return 'Unexpected special floating-point value ' + toString_0(value) + ' with key ' + key + '. By default, ' + 'non-finite floating point values are prohibited because they do not conform JSON specification. ' + "It is possible to deserialize them using 'JsonBuilder.allowSpecialFloatingPointValues = true'\n" + ('Current output: ' + toString_0(minify(output)));
}
function get_JsonDeserializationNamesKey() {
  _init_properties_JsonNamesMap_kt__cbbp0k();
  return JsonDeserializationNamesKey;
}
var JsonDeserializationNamesKey;
var JsonSerializationNamesKey;
function getJsonNameIndex(_this__u8e3s4, json, name) {
  _init_properties_JsonNamesMap_kt__cbbp0k();
  if (decodeCaseInsensitive(json, _this__u8e3s4)) {
    // Inline function 'kotlin.text.lowercase' call
    // Inline function 'kotlin.js.asDynamic' call
    var tmp$ret$1 = name.toLowerCase();
    return getJsonNameIndexSlowPath(_this__u8e3s4, json, tmp$ret$1);
  }
  var strategy = namingStrategy(_this__u8e3s4, json);
  if (!(strategy == null))
    return getJsonNameIndexSlowPath(_this__u8e3s4, json, name);
  var index = _this__u8e3s4.wi(name);
  if (!(index === -3))
    return index;
  if (!json.qu_1.tv_1)
    return index;
  return getJsonNameIndexSlowPath(_this__u8e3s4, json, name);
}
function namingStrategy(_this__u8e3s4, json) {
  _init_properties_JsonNamesMap_kt__cbbp0k();
  return equals(_this__u8e3s4.qi(), CLASS_getInstance()) ? json.qu_1.uv_1 : null;
}
function deserializationNamesMap(_this__u8e3s4, descriptor) {
  _init_properties_JsonNamesMap_kt__cbbp0k();
  var tmp = get_schemaCache(_this__u8e3s4);
  var tmp_0 = get_JsonDeserializationNamesKey();
  return tmp.kx(descriptor, tmp_0, deserializationNamesMap$lambda(descriptor, _this__u8e3s4));
}
function decodeCaseInsensitive(_this__u8e3s4, descriptor) {
  _init_properties_JsonNamesMap_kt__cbbp0k();
  return _this__u8e3s4.qu_1.vv_1 && equals(descriptor.qi(), ENUM_getInstance());
}
function getJsonNameIndexSlowPath(_this__u8e3s4, json, name) {
  _init_properties_JsonNamesMap_kt__cbbp0k();
  var tmp0_elvis_lhs = deserializationNamesMap(json, _this__u8e3s4).w1(name);
  return tmp0_elvis_lhs == null ? -3 : tmp0_elvis_lhs;
}
function buildDeserializationNamesMap(_this__u8e3s4, json) {
  _init_properties_JsonNamesMap_kt__cbbp0k();
  // Inline function 'kotlin.collections.mutableMapOf' call
  var builder = LinkedHashMap_init_$Create$();
  var useLowercaseEnums = decodeCaseInsensitive(json, _this__u8e3s4);
  var strategyForClasses = namingStrategy(_this__u8e3s4, json);
  var inductionVariable = 0;
  var last = _this__u8e3s4.ti();
  if (inductionVariable < last)
    do {
      var i = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      // Inline function 'kotlin.collections.filterIsInstance' call
      var tmp0 = _this__u8e3s4.xi(i);
      // Inline function 'kotlin.collections.filterIsInstanceTo' call
      var destination = ArrayList_init_$Create$();
      var _iterator__ex2g4s = tmp0.f();
      while (_iterator__ex2g4s.g()) {
        var element = _iterator__ex2g4s.h();
        if (element instanceof JsonNames) {
          destination.d(element);
        }
      }
      var tmp0_safe_receiver = singleOrNull(destination);
      var tmp1_safe_receiver = tmp0_safe_receiver == null ? null : tmp0_safe_receiver.lx_1;
      if (tmp1_safe_receiver == null)
        null;
      else {
        // Inline function 'kotlin.collections.forEach' call
        var inductionVariable_0 = 0;
        var last_0 = tmp1_safe_receiver.length;
        while (inductionVariable_0 < last_0) {
          var element_0 = tmp1_safe_receiver[inductionVariable_0];
          inductionVariable_0 = inductionVariable_0 + 1 | 0;
          var tmp;
          if (useLowercaseEnums) {
            // Inline function 'kotlin.text.lowercase' call
            // Inline function 'kotlin.js.asDynamic' call
            tmp = element_0.toLowerCase();
          } else {
            tmp = element_0;
          }
          buildDeserializationNamesMap$putOrThrow(builder, _this__u8e3s4, tmp, i);
        }
      }
      var tmp_0;
      if (useLowercaseEnums) {
        // Inline function 'kotlin.text.lowercase' call
        // Inline function 'kotlin.js.asDynamic' call
        tmp_0 = _this__u8e3s4.vi(i).toLowerCase();
      } else if (!(strategyForClasses == null)) {
        tmp_0 = strategyForClasses.mx(_this__u8e3s4, i, _this__u8e3s4.vi(i));
      } else {
        tmp_0 = null;
      }
      var nameToPut = tmp_0;
      if (nameToPut == null)
        null;
      else {
        // Inline function 'kotlin.let' call
        buildDeserializationNamesMap$putOrThrow(builder, _this__u8e3s4, nameToPut, i);
      }
    }
     while (inductionVariable < last);
  // Inline function 'kotlin.collections.ifEmpty' call
  var tmp_1;
  if (builder.o()) {
    tmp_1 = emptyMap();
  } else {
    tmp_1 = builder;
  }
  return tmp_1;
}
function buildDeserializationNamesMap$putOrThrow(_this__u8e3s4, $this_buildDeserializationNamesMap, name, index) {
  var entity = equals($this_buildDeserializationNamesMap.qi(), ENUM_getInstance()) ? 'enum value' : 'property';
  // Inline function 'kotlin.collections.contains' call
  // Inline function 'kotlin.collections.containsKey' call
  if ((isInterface(_this__u8e3s4, KtMap) ? _this__u8e3s4 : THROW_CCE()).u1(name)) {
    throw new JsonException("The suggested name '" + name + "' for " + entity + ' ' + $this_buildDeserializationNamesMap.vi(index) + ' is already one of the names for ' + entity + ' ' + ($this_buildDeserializationNamesMap.vi(getValue(_this__u8e3s4, name)) + ' in ' + toString_0($this_buildDeserializationNamesMap)));
  }
  // Inline function 'kotlin.collections.set' call
  _this__u8e3s4.a2(name, index);
}
function deserializationNamesMap$lambda($descriptor, $this_deserializationNamesMap) {
  return function () {
    return buildDeserializationNamesMap($descriptor, $this_deserializationNamesMap);
  };
}
var properties_initialized_JsonNamesMap_kt_ljpf42;
function _init_properties_JsonNamesMap_kt__cbbp0k() {
  if (!properties_initialized_JsonNamesMap_kt_ljpf42) {
    properties_initialized_JsonNamesMap_kt_ljpf42 = true;
    JsonDeserializationNamesKey = new Key();
    JsonSerializationNamesKey = new Key();
  }
}
function Tombstone() {
}
var Tombstone_instance;
function Tombstone_getInstance() {
  return Tombstone_instance;
}
function resize($this) {
  var newSize = imul($this.px_1, 2);
  $this.nx_1 = copyOf($this.nx_1, newSize);
  $this.ox_1 = copyOf_0($this.ox_1, newSize);
}
function JsonPath() {
  var tmp = this;
  // Inline function 'kotlin.arrayOfNulls' call
  tmp.nx_1 = Array(8);
  var tmp_0 = this;
  var tmp_1 = 0;
  var tmp_2 = new Int32Array(8);
  while (tmp_1 < 8) {
    tmp_2[tmp_1] = -1;
    tmp_1 = tmp_1 + 1 | 0;
  }
  tmp_0.ox_1 = tmp_2;
  this.px_1 = -1;
}
protoOf(JsonPath).qx = function (sd) {
  this.px_1 = this.px_1 + 1 | 0;
  var depth = this.px_1;
  if (depth === this.nx_1.length) {
    resize(this);
  }
  this.nx_1[depth] = sd;
};
protoOf(JsonPath).rx = function (index) {
  this.ox_1[this.px_1] = index;
};
protoOf(JsonPath).sx = function (key) {
  var tmp;
  if (!(this.ox_1[this.px_1] === -2)) {
    this.px_1 = this.px_1 + 1 | 0;
    tmp = this.px_1 === this.nx_1.length;
  } else {
    tmp = false;
  }
  if (tmp) {
    resize(this);
  }
  this.nx_1[this.px_1] = key;
  this.ox_1[this.px_1] = -2;
};
protoOf(JsonPath).tx = function () {
  if (this.ox_1[this.px_1] === -2) {
    this.nx_1[this.px_1] = Tombstone_instance;
  }
};
protoOf(JsonPath).ux = function () {
  var depth = this.px_1;
  if (this.ox_1[depth] === -2) {
    this.ox_1[depth] = -1;
    this.px_1 = this.px_1 - 1 | 0;
  }
  if (!(this.px_1 === -1)) {
    this.px_1 = this.px_1 - 1 | 0;
  }
};
protoOf(JsonPath).vx = function () {
  // Inline function 'kotlin.text.buildString' call
  // Inline function 'kotlin.apply' call
  var this_0 = StringBuilder_init_$Create$();
  this_0.o7('$');
  // Inline function 'kotlin.repeat' call
  var times = this.px_1 + 1 | 0;
  var inductionVariable = 0;
  if (inductionVariable < times)
    do {
      var index = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      var element = this.nx_1[index];
      if (!(element == null) ? isInterface(element, SerialDescriptor) : false) {
        if (equals(element.qi(), LIST_getInstance())) {
          if (!(this.ox_1[index] === -1)) {
            this_0.o7('[');
            this_0.ga(this.ox_1[index]);
            this_0.o7(']');
          }
        } else {
          var idx = this.ox_1[index];
          if (idx >= 0) {
            this_0.o7('.');
            this_0.o7(element.vi(idx));
          }
        }
      } else {
        if (!(element === Tombstone_instance)) {
          this_0.o7('[');
          this_0.o7("'");
          this_0.n7(element);
          this_0.o7("'");
          this_0.o7(']');
        }
      }
    }
     while (inductionVariable < times);
  return this_0.toString();
};
protoOf(JsonPath).toString = function () {
  return this.vx();
};
function readObject($this) {
  // Inline function 'kotlinx.serialization.json.internal.JsonTreeReader.readObjectImpl' call
  var lastToken = $this.wx_1.ay(6);
  if ($this.wx_1.by() === 4) {
    $this.wx_1.ix('Unexpected leading comma');
  }
  // Inline function 'kotlin.collections.linkedMapOf' call
  var result = LinkedHashMap_init_$Create$();
  $l$loop: while ($this.wx_1.cy()) {
    var key = $this.xx_1 ? $this.wx_1.ey() : $this.wx_1.dy();
    $this.wx_1.ay(5);
    var element = $this.fy();
    // Inline function 'kotlin.collections.set' call
    result.a2(key, element);
    lastToken = $this.wx_1.gy();
    var tmp0_subject = lastToken;
    if (tmp0_subject !== 4)
      if (tmp0_subject === 7)
        break $l$loop;
      else {
        $this.wx_1.ix('Expected end of the object or comma');
      }
  }
  if (lastToken === 6) {
    $this.wx_1.ay(7);
  } else if (lastToken === 4) {
    if (!$this.yx_1) {
      invalidTrailingComma($this.wx_1);
    }
    $this.wx_1.ay(7);
  }
  return new JsonObject(result);
}
function readObject_0($this, _this__u8e3s4, $completion) {
  var tmp = new $readObjectCOROUTINE$0($this, _this__u8e3s4, $completion);
  tmp.c8_1 = Unit_instance;
  tmp.d8_1 = null;
  return tmp.i8();
}
function readArray($this) {
  var lastToken = $this.wx_1.gy();
  if ($this.wx_1.by() === 4) {
    $this.wx_1.ix('Unexpected leading comma');
  }
  // Inline function 'kotlin.collections.arrayListOf' call
  var result = ArrayList_init_$Create$();
  while ($this.wx_1.cy()) {
    var element = $this.fy();
    result.d(element);
    lastToken = $this.wx_1.gy();
    if (!(lastToken === 4)) {
      var tmp0 = $this.wx_1;
      // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.require' call
      var condition = lastToken === 9;
      var position = tmp0.dv_1;
      if (!condition) {
        var tmp$ret$1 = 'Expected end of the array or comma';
        tmp0.ix(tmp$ret$1, position);
      }
    }
  }
  if (lastToken === 8) {
    $this.wx_1.ay(9);
  } else if (lastToken === 4) {
    if (!$this.yx_1) {
      invalidTrailingComma($this.wx_1, 'array');
    }
    $this.wx_1.ay(9);
  }
  return new JsonArray(result);
}
function readValue($this, isString) {
  var tmp;
  if ($this.xx_1 || !isString) {
    tmp = $this.wx_1.ey();
  } else {
    tmp = $this.wx_1.dy();
  }
  var string = tmp;
  if (!isString && string === 'null')
    return JsonNull_getInstance();
  return new JsonLiteral(string, isString);
}
function readDeepRecursive($this) {
  return invoke(new DeepRecursiveFunction(JsonTreeReader$readDeepRecursive$slambda_0($this, null)), Unit_instance);
}
function JsonTreeReader$readDeepRecursive$slambda(this$0, resultContinuation) {
  this.ez_1 = this$0;
  CoroutineImpl.call(this, resultContinuation);
}
protoOf(JsonTreeReader$readDeepRecursive$slambda).jz = function ($this$DeepRecursiveFunction, it, $completion) {
  var tmp = this.kz($this$DeepRecursiveFunction, it, $completion);
  tmp.c8_1 = Unit_instance;
  tmp.d8_1 = null;
  return tmp.i8();
};
protoOf(JsonTreeReader$readDeepRecursive$slambda).o8 = function (p1, p2, $completion) {
  var tmp = p1 instanceof DeepRecursiveScope ? p1 : THROW_CCE();
  return this.jz(tmp, p2 instanceof Unit ? p2 : THROW_CCE(), $completion);
};
protoOf(JsonTreeReader$readDeepRecursive$slambda).i8 = function () {
  var suspendResult = this.c8_1;
  $sm: do
    try {
      var tmp = this.a8_1;
      switch (tmp) {
        case 0:
          this.b8_1 = 3;
          this.hz_1 = this.ez_1.wx_1.by();
          if (this.hz_1 === 1) {
            this.iz_1 = readValue(this.ez_1, true);
            this.a8_1 = 2;
            continue $sm;
          } else {
            if (this.hz_1 === 0) {
              this.iz_1 = readValue(this.ez_1, false);
              this.a8_1 = 2;
              continue $sm;
            } else {
              if (this.hz_1 === 6) {
                this.a8_1 = 1;
                suspendResult = readObject_0(this.ez_1, this.fz_1, this);
                if (suspendResult === get_COROUTINE_SUSPENDED()) {
                  return suspendResult;
                }
                continue $sm;
              } else {
                if (this.hz_1 === 8) {
                  this.iz_1 = readArray(this.ez_1);
                  this.a8_1 = 2;
                  continue $sm;
                } else {
                  var tmp_0 = this;
                  this.ez_1.wx_1.ix("Can't begin reading element, unexpected token");
                }
              }
            }
          }

          break;
        case 1:
          this.iz_1 = suspendResult;
          this.a8_1 = 2;
          continue $sm;
        case 2:
          return this.iz_1;
        case 3:
          throw this.d8_1;
      }
    } catch ($p) {
      var e = $p;
      if (this.b8_1 === 3) {
        throw e;
      } else {
        this.a8_1 = this.b8_1;
        this.d8_1 = e;
      }
    }
   while (true);
};
protoOf(JsonTreeReader$readDeepRecursive$slambda).kz = function ($this$DeepRecursiveFunction, it, completion) {
  var i = new JsonTreeReader$readDeepRecursive$slambda(this.ez_1, completion);
  i.fz_1 = $this$DeepRecursiveFunction;
  i.gz_1 = it;
  return i;
};
function JsonTreeReader$readDeepRecursive$slambda_0(this$0, resultContinuation) {
  var i = new JsonTreeReader$readDeepRecursive$slambda(this$0, resultContinuation);
  var l = function ($this$DeepRecursiveFunction, it, $completion) {
    return i.jz($this$DeepRecursiveFunction, it, $completion);
  };
  l.$arity = 2;
  return l;
}
function $readObjectCOROUTINE$0(_this__u8e3s4, _this__u8e3s4_0, resultContinuation) {
  CoroutineImpl.call(this, resultContinuation);
  this.py_1 = _this__u8e3s4;
  this.qy_1 = _this__u8e3s4_0;
}
protoOf($readObjectCOROUTINE$0).i8 = function () {
  var suspendResult = this.c8_1;
  $sm: do
    try {
      var tmp = this.a8_1;
      switch (tmp) {
        case 0:
          this.b8_1 = 5;
          var tmp_0 = this;
          tmp_0.ry_1 = this.py_1;
          this.sy_1 = this.ry_1;
          this.ty_1 = this.sy_1.wx_1.ay(6);
          if (this.sy_1.wx_1.by() === 4) {
            this.sy_1.wx_1.ix('Unexpected leading comma');
          }

          var tmp_1 = this;
          tmp_1.uy_1 = LinkedHashMap_init_$Create$();
          this.a8_1 = 1;
          continue $sm;
        case 1:
          if (!this.sy_1.wx_1.cy()) {
            this.a8_1 = 4;
            continue $sm;
          }

          this.vy_1 = this.sy_1.xx_1 ? this.sy_1.wx_1.ey() : this.sy_1.wx_1.dy();
          this.sy_1.wx_1.ay(5);
          this.a8_1 = 2;
          suspendResult = this.qy_1.xf(Unit_instance, this);
          if (suspendResult === get_COROUTINE_SUSPENDED()) {
            return suspendResult;
          }

          continue $sm;
        case 2:
          var element = suspendResult;
          var tmp0 = this.uy_1;
          var key = this.vy_1;
          tmp0.a2(key, element);
          this.ty_1 = this.sy_1.wx_1.gy();
          var tmp0_subject = this.ty_1;
          if (tmp0_subject === 4) {
            this.a8_1 = 3;
            continue $sm;
          } else {
            if (tmp0_subject === 7) {
              this.a8_1 = 4;
              continue $sm;
            } else {
              this.sy_1.wx_1.ix('Expected end of the object or comma');
            }
          }

          break;
        case 3:
          this.a8_1 = 1;
          continue $sm;
        case 4:
          if (this.ty_1 === 6) {
            this.sy_1.wx_1.ay(7);
          } else if (this.ty_1 === 4) {
            if (!this.sy_1.yx_1) {
              invalidTrailingComma(this.sy_1.wx_1);
            }
            this.sy_1.wx_1.ay(7);
          }

          return new JsonObject(this.uy_1);
        case 5:
          throw this.d8_1;
      }
    } catch ($p) {
      var e = $p;
      if (this.b8_1 === 5) {
        throw e;
      } else {
        this.a8_1 = this.b8_1;
        this.d8_1 = e;
      }
    }
   while (true);
};
function JsonTreeReader(configuration, lexer) {
  this.wx_1 = lexer;
  this.xx_1 = configuration.kv_1;
  this.yx_1 = configuration.wv_1;
  this.zx_1 = 0;
}
protoOf(JsonTreeReader).fy = function () {
  var token = this.wx_1.by();
  var tmp;
  if (token === 1) {
    tmp = readValue(this, true);
  } else if (token === 0) {
    tmp = readValue(this, false);
  } else if (token === 6) {
    var tmp_0;
    this.zx_1 = this.zx_1 + 1 | 0;
    if (this.zx_1 === 200) {
      tmp_0 = readDeepRecursive(this);
    } else {
      tmp_0 = readObject(this);
    }
    var result = tmp_0;
    this.zx_1 = this.zx_1 - 1 | 0;
    tmp = result;
  } else if (token === 8) {
    tmp = readArray(this);
  } else {
    this.wx_1.ix('Cannot read Json element because of unexpected ' + tokenDescription(token));
  }
  return tmp;
};
function classDiscriminator(_this__u8e3s4, json) {
  var _iterator__ex2g4s = _this__u8e3s4.ui().f();
  while (_iterator__ex2g4s.g()) {
    var annotation = _iterator__ex2g4s.h();
    if (annotation instanceof JsonClassDiscriminator)
      return annotation.lz_1;
  }
  return json.qu_1.rv_1;
}
function Key() {
}
function DescriptorSchemaCache() {
  this.jx_1 = createMapForCache(16);
}
protoOf(DescriptorSchemaCache).mz = function (descriptor, key, value) {
  // Inline function 'kotlin.collections.getOrPut' call
  var this_0 = this.jx_1;
  var value_0 = this_0.w1(descriptor);
  var tmp;
  if (value_0 == null) {
    var answer = createMapForCache(2);
    this_0.a2(descriptor, answer);
    tmp = answer;
  } else {
    tmp = value_0;
  }
  var tmp2 = tmp;
  var tmp3 = key instanceof Key ? key : THROW_CCE();
  // Inline function 'kotlin.collections.set' call
  var value_1 = !(value == null) ? value : THROW_CCE();
  tmp2.a2(tmp3, value_1);
};
protoOf(DescriptorSchemaCache).kx = function (descriptor, key, defaultValue) {
  var tmp0_safe_receiver = this.nz(descriptor, key);
  if (tmp0_safe_receiver == null)
    null;
  else {
    // Inline function 'kotlin.let' call
    return tmp0_safe_receiver;
  }
  var value = defaultValue();
  this.mz(descriptor, key, value);
  return value;
};
protoOf(DescriptorSchemaCache).nz = function (descriptor, key) {
  var tmp0_safe_receiver = this.jx_1.w1(descriptor);
  var tmp;
  if (tmp0_safe_receiver == null) {
    tmp = null;
  } else {
    tmp = tmp0_safe_receiver.w1(key instanceof Key ? key : THROW_CCE());
  }
  var tmp_0 = tmp;
  return !(tmp_0 == null) ? tmp_0 : null;
};
function DiscriminatorHolder(discriminatorToSkip) {
  this.oz_1 = discriminatorToSkip;
}
function trySkip($this, _this__u8e3s4, unknownKey) {
  if (_this__u8e3s4 == null)
    return false;
  if (_this__u8e3s4.oz_1 === unknownKey) {
    _this__u8e3s4.oz_1 = null;
    return true;
  }
  return false;
}
function skipLeftoverElements($this, descriptor) {
  while (!($this.el(descriptor) === -1)) {
  }
}
function checkLeadingComma($this) {
  if ($this.xu_1.by() === 4) {
    $this.xu_1.ix('Unexpected leading comma');
  }
}
function decodeMapIndex($this) {
  var hasComma = false;
  var decodingKey = !(($this.zu_1 % 2 | 0) === 0);
  if (decodingKey) {
    if (!($this.zu_1 === -1)) {
      hasComma = $this.xu_1.qz();
    }
  } else {
    $this.xu_1.pz(_Char___init__impl__6a9atx(58));
  }
  var tmp;
  if ($this.xu_1.cy()) {
    if (decodingKey) {
      if ($this.zu_1 === -1) {
        var tmp0 = $this.xu_1;
        // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.require' call
        var condition = !hasComma;
        var position = tmp0.dv_1;
        if (!condition) {
          var tmp$ret$0 = 'Unexpected leading comma';
          tmp0.ix(tmp$ret$0, position);
        }
      } else {
        var tmp3 = $this.xu_1;
        // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.require' call
        var condition_0 = hasComma;
        var position_0 = tmp3.dv_1;
        if (!condition_0) {
          var tmp$ret$2 = 'Expected comma after the key-value pair';
          tmp3.ix(tmp$ret$2, position_0);
        }
      }
    }
    $this.zu_1 = $this.zu_1 + 1 | 0;
    tmp = $this.zu_1;
  } else {
    if (hasComma && !$this.vu_1.qu_1.wv_1) {
      invalidTrailingComma($this.xu_1);
    }
    tmp = -1;
  }
  return tmp;
}
function coerceInputValue($this, descriptor, index) {
  var tmp0 = $this.vu_1;
  var tmp$ret$1;
  $l$block_2: {
    // Inline function 'kotlinx.serialization.json.internal.tryCoerceValue' call
    var isOptional = descriptor.zi(index);
    var elementDescriptor = descriptor.yi(index);
    var tmp;
    if (isOptional && !elementDescriptor.ri()) {
      tmp = $this.xu_1.rz(true);
    } else {
      tmp = false;
    }
    if (tmp) {
      tmp$ret$1 = true;
      break $l$block_2;
    }
    if (equals(elementDescriptor.qi(), ENUM_getInstance())) {
      var tmp_0;
      if (elementDescriptor.ri()) {
        tmp_0 = $this.xu_1.rz(false);
      } else {
        tmp_0 = false;
      }
      if (tmp_0) {
        tmp$ret$1 = false;
        break $l$block_2;
      }
      var tmp0_elvis_lhs = $this.xu_1.sz($this.bv_1.kv_1);
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        tmp$ret$1 = false;
        break $l$block_2;
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      var enumValue = tmp_1;
      var enumIndex = getJsonNameIndex(elementDescriptor, tmp0, enumValue);
      var coerceToNull = !tmp0.qu_1.nv_1 && elementDescriptor.ri();
      if (enumIndex === -3 && (isOptional || coerceToNull)) {
        $this.xu_1.dy();
        tmp$ret$1 = true;
        break $l$block_2;
      }
    }
    tmp$ret$1 = false;
  }
  return tmp$ret$1;
}
function decodeObjectIndex($this, descriptor) {
  var hasComma = $this.xu_1.qz();
  while ($this.xu_1.cy()) {
    hasComma = false;
    var key = decodeStringKey($this);
    $this.xu_1.pz(_Char___init__impl__6a9atx(58));
    var index = getJsonNameIndex(descriptor, $this.vu_1, key);
    var tmp;
    if (!(index === -3)) {
      var tmp_0;
      if ($this.bv_1.pv_1 && coerceInputValue($this, descriptor, index)) {
        hasComma = $this.xu_1.qz();
        tmp_0 = false;
      } else {
        var tmp0_safe_receiver = $this.cv_1;
        if (tmp0_safe_receiver == null)
          null;
        else {
          tmp0_safe_receiver.fx(index);
        }
        return index;
      }
      tmp = tmp_0;
    } else {
      tmp = true;
    }
    var isUnknown = tmp;
    if (isUnknown) {
      hasComma = handleUnknown($this, key);
    }
  }
  if (hasComma && !$this.vu_1.qu_1.wv_1) {
    invalidTrailingComma($this.xu_1);
  }
  var tmp1_safe_receiver = $this.cv_1;
  var tmp2_elvis_lhs = tmp1_safe_receiver == null ? null : tmp1_safe_receiver.gx();
  return tmp2_elvis_lhs == null ? -1 : tmp2_elvis_lhs;
}
function handleUnknown($this, key) {
  if ($this.bv_1.jv_1 || trySkip($this, $this.av_1, key)) {
    $this.xu_1.uz($this.bv_1.kv_1);
  } else {
    $this.xu_1.tz(key);
  }
  return $this.xu_1.qz();
}
function decodeListIndex($this) {
  var hasComma = $this.xu_1.qz();
  var tmp;
  if ($this.xu_1.cy()) {
    if (!($this.zu_1 === -1) && !hasComma) {
      $this.xu_1.ix('Expected end of the array or comma');
    }
    $this.zu_1 = $this.zu_1 + 1 | 0;
    tmp = $this.zu_1;
  } else {
    if (hasComma && !$this.vu_1.qu_1.wv_1) {
      invalidTrailingComma($this.xu_1, 'array');
    }
    tmp = -1;
  }
  return tmp;
}
function decodeStringKey($this) {
  var tmp;
  if ($this.bv_1.kv_1) {
    tmp = $this.xu_1.wz();
  } else {
    tmp = $this.xu_1.vz();
  }
  return tmp;
}
function StreamingJsonDecoder(json, mode, lexer, descriptor, discriminatorHolder) {
  AbstractDecoder.call(this);
  this.vu_1 = json;
  this.wu_1 = mode;
  this.xu_1 = lexer;
  this.yu_1 = this.vu_1.cl();
  this.zu_1 = -1;
  this.av_1 = discriminatorHolder;
  this.bv_1 = this.vu_1.qu_1;
  this.cv_1 = this.bv_1.nv_1 ? null : new JsonElementMarker(descriptor);
}
protoOf(StreamingJsonDecoder).zv = function () {
  return this.vu_1;
};
protoOf(StreamingJsonDecoder).cl = function () {
  return this.yu_1;
};
protoOf(StreamingJsonDecoder).aw = function () {
  return (new JsonTreeReader(this.vu_1.qu_1, this.xu_1)).fy();
};
protoOf(StreamingJsonDecoder).ok = function (deserializer) {
  try {
    var tmp;
    if (!(deserializer instanceof AbstractPolymorphicSerializer)) {
      tmp = true;
    } else {
      tmp = this.vu_1.qu_1.qv_1;
    }
    if (tmp) {
      return deserializer.ii(this);
    }
    var discriminator = classDiscriminator(deserializer.hi(), this.vu_1);
    var tmp0_elvis_lhs = this.xu_1.xz(discriminator, this.bv_1.kv_1);
    var tmp_0;
    if (tmp0_elvis_lhs == null) {
      var tmp1 = isInterface(deserializer, DeserializationStrategy) ? deserializer : THROW_CCE();
      var tmp$ret$0;
      $l$block: {
        // Inline function 'kotlinx.serialization.json.internal.decodeSerializableValuePolymorphic' call
        var tmp_1;
        if (!(tmp1 instanceof AbstractPolymorphicSerializer)) {
          tmp_1 = true;
        } else {
          tmp_1 = this.zv().qu_1.qv_1;
        }
        if (tmp_1) {
          tmp$ret$0 = tmp1.ii(this);
          break $l$block;
        }
        var discriminator_0 = classDiscriminator(tmp1.hi(), this.zv());
        var tmp0 = this.aw();
        // Inline function 'kotlinx.serialization.json.internal.cast' call
        var serialName = tmp1.hi().pi();
        if (!(tmp0 instanceof JsonObject)) {
          var tmp_2 = getKClass(JsonObject).z8();
          var tmp_3 = getKClassFromExpression(tmp0).z8();
          var tmp$ret$1 = this.xu_1.ev_1.vx();
          throw JsonDecodingException_0(-1, 'Expected ' + tmp_2 + ', but had ' + tmp_3 + ' as the serialized body of ' + serialName + ' at element: ' + tmp$ret$1, toString_0(tmp0));
        }
        var jsonTree = tmp0;
        var tmp0_safe_receiver = jsonTree.ob(discriminator_0);
        var tmp1_safe_receiver = tmp0_safe_receiver == null ? null : get_jsonPrimitive(tmp0_safe_receiver);
        var type = tmp1_safe_receiver == null ? null : get_contentOrNull(tmp1_safe_receiver);
        var tmp_4;
        try {
          tmp_4 = findPolymorphicSerializer(tmp1, this, type);
        } catch ($p) {
          var tmp_5;
          if ($p instanceof SerializationException) {
            var it = $p;
            throw JsonDecodingException_0(-1, ensureNotNull(it.message), jsonTree.toString());
          } else {
            throw $p;
          }
        }
        var tmp_6 = tmp_4;
        var actualSerializer = isInterface(tmp_6, DeserializationStrategy) ? tmp_6 : THROW_CCE();
        tmp$ret$0 = readPolymorphicJson(this.zv(), discriminator_0, jsonTree, actualSerializer);
      }
      return tmp$ret$0;
    } else {
      tmp_0 = tmp0_elvis_lhs;
    }
    var type_0 = tmp_0;
    var tmp_7;
    try {
      tmp_7 = findPolymorphicSerializer(deserializer, this, type_0);
    } catch ($p) {
      var tmp_8;
      if ($p instanceof SerializationException) {
        var it_0 = $p;
        var message = removeSuffix(substringBefore(ensureNotNull(it_0.message), _Char___init__impl__6a9atx(10)), '.');
        var hint = substringAfter(ensureNotNull(it_0.message), _Char___init__impl__6a9atx(10), '');
        this.xu_1.ix(message, VOID, hint);
      } else {
        throw $p;
      }
      tmp_7 = tmp_8;
    }
    var tmp_9 = tmp_7;
    var actualSerializer_0 = isInterface(tmp_9, DeserializationStrategy) ? tmp_9 : THROW_CCE();
    this.av_1 = new DiscriminatorHolder(discriminator);
    return actualSerializer_0.ii(this);
  } catch ($p) {
    if ($p instanceof MissingFieldException) {
      var e = $p;
      if (contains_0(ensureNotNull(e.message), 'at path'))
        throw e;
      throw new MissingFieldException(e.li_1, plus(e.message, ' at path: ') + this.xu_1.ev_1.vx(), e);
    } else {
      throw $p;
    }
  }
};
protoOf(StreamingJsonDecoder).pk = function (descriptor) {
  var newMode = switchMode(this.vu_1, descriptor);
  this.xu_1.ev_1.qx(descriptor);
  this.xu_1.pz(newMode.a10_1);
  checkLeadingComma(this);
  var tmp;
  switch (newMode.e2_1) {
    case 1:
    case 2:
    case 3:
      tmp = new StreamingJsonDecoder(this.vu_1, newMode, this.xu_1, descriptor, this.av_1);
      break;
    default:
      var tmp_0;
      if (this.wu_1.equals(newMode) && this.vu_1.qu_1.nv_1) {
        tmp_0 = this;
      } else {
        tmp_0 = new StreamingJsonDecoder(this.vu_1, newMode, this.xu_1, descriptor, this.av_1);
      }

      tmp = tmp_0;
      break;
  }
  return tmp;
};
protoOf(StreamingJsonDecoder).qk = function (descriptor) {
  if (this.vu_1.qu_1.jv_1 && descriptor.ti() === 0) {
    skipLeftoverElements(this, descriptor);
  }
  if (this.xu_1.qz() && !this.vu_1.qu_1.wv_1) {
    invalidTrailingComma(this.xu_1, '');
  }
  this.xu_1.pz(this.wu_1.b10_1);
  this.xu_1.ev_1.ux();
};
protoOf(StreamingJsonDecoder).bk = function () {
  var tmp;
  var tmp0_safe_receiver = this.cv_1;
  var tmp1_elvis_lhs = tmp0_safe_receiver == null ? null : tmp0_safe_receiver.ex_1;
  if (!(tmp1_elvis_lhs == null ? false : tmp1_elvis_lhs)) {
    tmp = !this.xu_1.c10();
  } else {
    tmp = false;
  }
  return tmp;
};
protoOf(StreamingJsonDecoder).ck = function () {
  return null;
};
protoOf(StreamingJsonDecoder).al = function (descriptor, index, deserializer, previousValue) {
  var isMapKey = this.wu_1.equals(WriteMode_MAP_getInstance()) && (index & 1) === 0;
  if (isMapKey) {
    this.xu_1.ev_1.tx();
  }
  var value = protoOf(AbstractDecoder).al.call(this, descriptor, index, deserializer, previousValue);
  if (isMapKey) {
    this.xu_1.ev_1.sx(value);
  }
  return value;
};
protoOf(StreamingJsonDecoder).el = function (descriptor) {
  var index;
  switch (this.wu_1.e2_1) {
    case 0:
      index = decodeObjectIndex(this, descriptor);
      break;
    case 2:
      index = decodeMapIndex(this);
      break;
    default:
      index = decodeListIndex(this);
      break;
  }
  if (!this.wu_1.equals(WriteMode_MAP_getInstance())) {
    this.xu_1.ev_1.rx(index);
  }
  return index;
};
protoOf(StreamingJsonDecoder).dk = function () {
  return this.xu_1.d10();
};
protoOf(StreamingJsonDecoder).ek = function () {
  var value = this.xu_1.iw();
  if (!value.equals(toLong(value.x2()))) {
    this.xu_1.ix("Failed to parse byte for input '" + value.toString() + "'");
  }
  return value.x2();
};
protoOf(StreamingJsonDecoder).fk = function () {
  var value = this.xu_1.iw();
  if (!value.equals(toLong(value.y2()))) {
    this.xu_1.ix("Failed to parse short for input '" + value.toString() + "'");
  }
  return value.y2();
};
protoOf(StreamingJsonDecoder).gk = function () {
  var value = this.xu_1.iw();
  if (!value.equals(toLong(value.b1()))) {
    this.xu_1.ix("Failed to parse int for input '" + value.toString() + "'");
  }
  return value.b1();
};
protoOf(StreamingJsonDecoder).hk = function () {
  return this.xu_1.iw();
};
protoOf(StreamingJsonDecoder).ik = function () {
  var tmp0 = this.xu_1;
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.parseString' call
    var input = tmp0.ey();
    try {
      // Inline function 'kotlin.text.toFloat' call
      // Inline function 'kotlin.js.unsafeCast' call
      // Inline function 'kotlin.js.asDynamic' call
      tmp$ret$4 = toDouble(input);
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        tmp0.ix("Failed to parse type '" + 'float' + "' for input '" + input + "'");
      } else {
        throw $p;
      }
    }
  }
  var result = tmp$ret$4;
  var specialFp = this.vu_1.qu_1.sv_1;
  if (specialFp || isFinite(result))
    return result;
  throwInvalidFloatingPointDecoded(this.xu_1, result);
};
protoOf(StreamingJsonDecoder).jk = function () {
  var tmp0 = this.xu_1;
  var tmp$ret$1;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.parseString' call
    var input = tmp0.ey();
    try {
      tmp$ret$1 = toDouble(input);
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        tmp0.ix("Failed to parse type '" + 'double' + "' for input '" + input + "'");
      } else {
        throw $p;
      }
    }
  }
  var result = tmp$ret$1;
  var specialFp = this.vu_1.qu_1.sv_1;
  if (specialFp || isFinite_0(result))
    return result;
  throwInvalidFloatingPointDecoded(this.xu_1, result);
};
protoOf(StreamingJsonDecoder).kk = function () {
  var string = this.xu_1.ey();
  if (!(string.length === 1)) {
    this.xu_1.ix("Expected single char, but got '" + string + "'");
  }
  return charSequenceGet(string, 0);
};
protoOf(StreamingJsonDecoder).lk = function () {
  var tmp;
  if (this.bv_1.kv_1) {
    tmp = this.xu_1.wz();
  } else {
    tmp = this.xu_1.dy();
  }
  return tmp;
};
protoOf(StreamingJsonDecoder).mk = function (descriptor) {
  return get_isUnsignedNumber(descriptor) ? new JsonDecoderForUnsignedTypes(this.xu_1, this.vu_1) : protoOf(AbstractDecoder).mk.call(this, descriptor);
};
function JsonDecoderForUnsignedTypes(lexer, json) {
  AbstractDecoder.call(this);
  this.e10_1 = lexer;
  this.f10_1 = json.cl();
}
protoOf(JsonDecoderForUnsignedTypes).cl = function () {
  return this.f10_1;
};
protoOf(JsonDecoderForUnsignedTypes).el = function (descriptor) {
  var message = 'unsupported';
  throw IllegalStateException_init_$Create$(toString_0(message));
};
protoOf(JsonDecoderForUnsignedTypes).gk = function () {
  var tmp0 = this.e10_1;
  var tmp$ret$2;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.parseString' call
    var input = tmp0.ey();
    try {
      // Inline function 'kotlin.UInt.toInt' call
      var this_0 = toUInt(input);
      tmp$ret$2 = _UInt___get_data__impl__f0vqqw(this_0);
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        tmp0.ix("Failed to parse type '" + 'UInt' + "' for input '" + input + "'");
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$2;
};
protoOf(JsonDecoderForUnsignedTypes).hk = function () {
  var tmp0 = this.e10_1;
  var tmp$ret$2;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.parseString' call
    var input = tmp0.ey();
    try {
      // Inline function 'kotlin.ULong.toLong' call
      var this_0 = toULong(input);
      tmp$ret$2 = _ULong___get_data__impl__fggpzb(this_0);
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        tmp0.ix("Failed to parse type '" + 'ULong' + "' for input '" + input + "'");
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$2;
};
protoOf(JsonDecoderForUnsignedTypes).ek = function () {
  var tmp0 = this.e10_1;
  var tmp$ret$2;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.parseString' call
    var input = tmp0.ey();
    try {
      // Inline function 'kotlin.UByte.toByte' call
      var this_0 = toUByte(input);
      tmp$ret$2 = _UByte___get_data__impl__jof9qr(this_0);
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        tmp0.ix("Failed to parse type '" + 'UByte' + "' for input '" + input + "'");
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$2;
};
protoOf(JsonDecoderForUnsignedTypes).fk = function () {
  var tmp0 = this.e10_1;
  var tmp$ret$2;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.parseString' call
    var input = tmp0.ey();
    try {
      // Inline function 'kotlin.UShort.toShort' call
      var this_0 = toUShort(input);
      tmp$ret$2 = _UShort___get_data__impl__g0245(this_0);
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        tmp0.ix("Failed to parse type '" + 'UShort' + "' for input '" + input + "'");
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$2;
};
function get_unsignedNumberDescriptors() {
  _init_properties_StreamingJsonEncoder_kt__pn1bsi();
  return unsignedNumberDescriptors;
}
var unsignedNumberDescriptors;
function get_isUnsignedNumber(_this__u8e3s4) {
  _init_properties_StreamingJsonEncoder_kt__pn1bsi();
  return _this__u8e3s4.si() && get_unsignedNumberDescriptors().p(_this__u8e3s4);
}
var properties_initialized_StreamingJsonEncoder_kt_6ifwwk;
function _init_properties_StreamingJsonEncoder_kt__pn1bsi() {
  if (!properties_initialized_StreamingJsonEncoder_kt_6ifwwk) {
    properties_initialized_StreamingJsonEncoder_kt_6ifwwk = true;
    unsignedNumberDescriptors = setOf([serializer_0(Companion_getInstance()).hi(), serializer_1(Companion_getInstance_0()).hi(), serializer_2(Companion_getInstance_1()).hi(), serializer_3(Companion_getInstance_2()).hi()]);
  }
}
function get_ESCAPE_STRINGS() {
  _init_properties_StringOps_kt__fcy1db();
  return ESCAPE_STRINGS;
}
var ESCAPE_STRINGS;
var ESCAPE_MARKERS;
function toHexChar(i) {
  _init_properties_StringOps_kt__fcy1db();
  var d = i & 15;
  var tmp;
  if (d < 10) {
    // Inline function 'kotlin.code' call
    var this_0 = _Char___init__impl__6a9atx(48);
    var tmp$ret$0 = Char__toInt_impl_vasixd(this_0);
    tmp = numberToChar(d + tmp$ret$0 | 0);
  } else {
    var tmp_0 = d - 10 | 0;
    // Inline function 'kotlin.code' call
    var this_1 = _Char___init__impl__6a9atx(97);
    var tmp$ret$1 = Char__toInt_impl_vasixd(this_1);
    tmp = numberToChar(tmp_0 + tmp$ret$1 | 0);
  }
  return tmp;
}
function printQuoted(_this__u8e3s4, value) {
  _init_properties_StringOps_kt__fcy1db();
  _this__u8e3s4.p7(_Char___init__impl__6a9atx(34));
  var lastPos = 0;
  var inductionVariable = 0;
  var last = charSequenceLength(value) - 1 | 0;
  if (inductionVariable <= last)
    do {
      var i = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      // Inline function 'kotlin.code' call
      var this_0 = charSequenceGet(value, i);
      var c = Char__toInt_impl_vasixd(this_0);
      if (c < get_ESCAPE_STRINGS().length && !(get_ESCAPE_STRINGS()[c] == null)) {
        _this__u8e3s4.da(value, lastPos, i);
        _this__u8e3s4.o7(get_ESCAPE_STRINGS()[c]);
        lastPos = i + 1 | 0;
      }
    }
     while (inductionVariable <= last);
  if (!(lastPos === 0))
    _this__u8e3s4.da(value, lastPos, value.length);
  else
    _this__u8e3s4.o7(value);
  _this__u8e3s4.p7(_Char___init__impl__6a9atx(34));
}
function toBooleanStrictOrNull(_this__u8e3s4) {
  _init_properties_StringOps_kt__fcy1db();
  return equals_0(_this__u8e3s4, 'true', true) ? true : equals_0(_this__u8e3s4, 'false', true) ? false : null;
}
var properties_initialized_StringOps_kt_wzaea7;
function _init_properties_StringOps_kt__fcy1db() {
  if (!properties_initialized_StringOps_kt_wzaea7) {
    properties_initialized_StringOps_kt_wzaea7 = true;
    // Inline function 'kotlin.arrayOfNulls' call
    // Inline function 'kotlin.apply' call
    var this_0 = Array(93);
    var inductionVariable = 0;
    if (inductionVariable <= 31)
      do {
        var c = inductionVariable;
        inductionVariable = inductionVariable + 1 | 0;
        var c1 = toHexChar(c >> 12);
        var c2 = toHexChar(c >> 8);
        var c3 = toHexChar(c >> 4);
        var c4 = toHexChar(c);
        this_0[c] = '\\u' + toString_1(c1) + toString_1(c2) + toString_1(c3) + toString_1(c4);
      }
       while (inductionVariable <= 31);
    // Inline function 'kotlin.code' call
    var this_1 = _Char___init__impl__6a9atx(34);
    this_0[Char__toInt_impl_vasixd(this_1)] = '\\"';
    // Inline function 'kotlin.code' call
    var this_2 = _Char___init__impl__6a9atx(92);
    this_0[Char__toInt_impl_vasixd(this_2)] = '\\\\';
    // Inline function 'kotlin.code' call
    var this_3 = _Char___init__impl__6a9atx(9);
    this_0[Char__toInt_impl_vasixd(this_3)] = '\\t';
    // Inline function 'kotlin.code' call
    var this_4 = _Char___init__impl__6a9atx(8);
    this_0[Char__toInt_impl_vasixd(this_4)] = '\\b';
    // Inline function 'kotlin.code' call
    var this_5 = _Char___init__impl__6a9atx(10);
    this_0[Char__toInt_impl_vasixd(this_5)] = '\\n';
    // Inline function 'kotlin.code' call
    var this_6 = _Char___init__impl__6a9atx(13);
    this_0[Char__toInt_impl_vasixd(this_6)] = '\\r';
    this_0[12] = '\\f';
    ESCAPE_STRINGS = this_0;
    // Inline function 'kotlin.apply' call
    var this_7 = new Int8Array(93);
    var inductionVariable_0 = 0;
    if (inductionVariable_0 <= 31)
      do {
        var c_0 = inductionVariable_0;
        inductionVariable_0 = inductionVariable_0 + 1 | 0;
        this_7[c_0] = 1;
      }
       while (inductionVariable_0 <= 31);
    // Inline function 'kotlin.code' call
    var this_8 = _Char___init__impl__6a9atx(34);
    var tmp = Char__toInt_impl_vasixd(this_8);
    // Inline function 'kotlin.code' call
    var this_9 = _Char___init__impl__6a9atx(34);
    var tmp$ret$1 = Char__toInt_impl_vasixd(this_9);
    this_7[tmp] = toByte(tmp$ret$1);
    // Inline function 'kotlin.code' call
    var this_10 = _Char___init__impl__6a9atx(92);
    var tmp_0 = Char__toInt_impl_vasixd(this_10);
    // Inline function 'kotlin.code' call
    var this_11 = _Char___init__impl__6a9atx(92);
    var tmp$ret$3 = Char__toInt_impl_vasixd(this_11);
    this_7[tmp_0] = toByte(tmp$ret$3);
    // Inline function 'kotlin.code' call
    var this_12 = _Char___init__impl__6a9atx(9);
    var tmp_1 = Char__toInt_impl_vasixd(this_12);
    // Inline function 'kotlin.code' call
    var this_13 = _Char___init__impl__6a9atx(116);
    var tmp$ret$5 = Char__toInt_impl_vasixd(this_13);
    this_7[tmp_1] = toByte(tmp$ret$5);
    // Inline function 'kotlin.code' call
    var this_14 = _Char___init__impl__6a9atx(8);
    var tmp_2 = Char__toInt_impl_vasixd(this_14);
    // Inline function 'kotlin.code' call
    var this_15 = _Char___init__impl__6a9atx(98);
    var tmp$ret$7 = Char__toInt_impl_vasixd(this_15);
    this_7[tmp_2] = toByte(tmp$ret$7);
    // Inline function 'kotlin.code' call
    var this_16 = _Char___init__impl__6a9atx(10);
    var tmp_3 = Char__toInt_impl_vasixd(this_16);
    // Inline function 'kotlin.code' call
    var this_17 = _Char___init__impl__6a9atx(110);
    var tmp$ret$9 = Char__toInt_impl_vasixd(this_17);
    this_7[tmp_3] = toByte(tmp$ret$9);
    // Inline function 'kotlin.code' call
    var this_18 = _Char___init__impl__6a9atx(13);
    var tmp_4 = Char__toInt_impl_vasixd(this_18);
    // Inline function 'kotlin.code' call
    var this_19 = _Char___init__impl__6a9atx(114);
    var tmp$ret$11 = Char__toInt_impl_vasixd(this_19);
    this_7[tmp_4] = toByte(tmp$ret$11);
    // Inline function 'kotlin.code' call
    var this_20 = _Char___init__impl__6a9atx(102);
    var tmp$ret$12 = Char__toInt_impl_vasixd(this_20);
    this_7[12] = toByte(tmp$ret$12);
    ESCAPE_MARKERS = this_7;
  }
}
function unparsedPrimitive($this, literal, primitive, tag) {
  var type = startsWith(primitive, 'i') ? 'an ' + primitive : 'a ' + primitive;
  throw JsonDecodingException_0(-1, "Failed to parse literal '" + literal.toString() + "' as " + type + ' value at element: ' + $this.m10(tag), toString_0($this.n10()));
}
function AbstractJsonTreeDecoder(json, value, polymorphicDiscriminator) {
  polymorphicDiscriminator = polymorphicDiscriminator === VOID ? null : polymorphicDiscriminator;
  NamedValueDecoder.call(this);
  this.i10_1 = json;
  this.j10_1 = value;
  this.k10_1 = polymorphicDiscriminator;
  this.l10_1 = this.zv().qu_1;
}
protoOf(AbstractJsonTreeDecoder).zv = function () {
  return this.i10_1;
};
protoOf(AbstractJsonTreeDecoder).t1 = function () {
  return this.j10_1;
};
protoOf(AbstractJsonTreeDecoder).cl = function () {
  return this.zv().cl();
};
protoOf(AbstractJsonTreeDecoder).n10 = function () {
  var tmp0_safe_receiver = this.jt();
  var tmp;
  if (tmp0_safe_receiver == null) {
    tmp = null;
  } else {
    // Inline function 'kotlin.let' call
    tmp = this.o10(tmp0_safe_receiver);
  }
  var tmp1_elvis_lhs = tmp;
  return tmp1_elvis_lhs == null ? this.t1() : tmp1_elvis_lhs;
};
protoOf(AbstractJsonTreeDecoder).m10 = function (currentTag) {
  return this.lt() + ('.' + currentTag);
};
protoOf(AbstractJsonTreeDecoder).aw = function () {
  return this.n10();
};
protoOf(AbstractJsonTreeDecoder).ok = function (deserializer) {
  var tmp$ret$0;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.decodeSerializableValuePolymorphic' call
    var tmp;
    if (!(deserializer instanceof AbstractPolymorphicSerializer)) {
      tmp = true;
    } else {
      tmp = this.zv().qu_1.qv_1;
    }
    if (tmp) {
      tmp$ret$0 = deserializer.ii(this);
      break $l$block;
    }
    var discriminator = classDiscriminator(deserializer.hi(), this.zv());
    var tmp0 = this.aw();
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var serialName = deserializer.hi().pi();
    if (!(tmp0 instanceof JsonObject)) {
      var tmp_0 = getKClass(JsonObject).z8();
      var tmp_1 = getKClassFromExpression(tmp0).z8();
      var tmp$ret$1 = this.lt();
      throw JsonDecodingException_0(-1, 'Expected ' + tmp_0 + ', but had ' + tmp_1 + ' as the serialized body of ' + serialName + ' at element: ' + tmp$ret$1, toString_0(tmp0));
    }
    var jsonTree = tmp0;
    var tmp0_safe_receiver = jsonTree.ob(discriminator);
    var tmp1_safe_receiver = tmp0_safe_receiver == null ? null : get_jsonPrimitive(tmp0_safe_receiver);
    var type = tmp1_safe_receiver == null ? null : get_contentOrNull(tmp1_safe_receiver);
    var tmp_2;
    try {
      tmp_2 = findPolymorphicSerializer(deserializer, this, type);
    } catch ($p) {
      var tmp_3;
      if ($p instanceof SerializationException) {
        var it = $p;
        throw JsonDecodingException_0(-1, ensureNotNull(it.message), jsonTree.toString());
      } else {
        throw $p;
      }
    }
    var tmp_4 = tmp_2;
    var actualSerializer = isInterface(tmp_4, DeserializationStrategy) ? tmp_4 : THROW_CCE();
    tmp$ret$0 = readPolymorphicJson(this.zv(), discriminator, jsonTree, actualSerializer);
  }
  return tmp$ret$0;
};
protoOf(AbstractJsonTreeDecoder).kt = function (parentName, childName) {
  return childName;
};
protoOf(AbstractJsonTreeDecoder).pk = function (descriptor) {
  var currentObject = this.n10();
  var tmp0_subject = descriptor.qi();
  var tmp;
  var tmp_0;
  if (equals(tmp0_subject, LIST_getInstance())) {
    tmp_0 = true;
  } else {
    tmp_0 = tmp0_subject instanceof PolymorphicKind;
  }
  if (tmp_0) {
    var tmp_1 = this.zv();
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var serialName = descriptor.pi();
    if (!(currentObject instanceof JsonArray)) {
      var tmp_2 = getKClass(JsonArray).z8();
      var tmp_3 = getKClassFromExpression(currentObject).z8();
      var tmp$ret$0 = this.lt();
      throw JsonDecodingException_0(-1, 'Expected ' + tmp_2 + ', but had ' + tmp_3 + ' as the serialized body of ' + serialName + ' at element: ' + tmp$ret$0, toString_0(currentObject));
    }
    tmp = new JsonTreeListDecoder(tmp_1, currentObject);
  } else {
    if (equals(tmp0_subject, MAP_getInstance())) {
      // Inline function 'kotlinx.serialization.json.internal.selectMapMode' call
      var this_0 = this.zv();
      var keyDescriptor = carrierDescriptor(descriptor.yi(0), this_0.cl());
      var keyKind = keyDescriptor.qi();
      var tmp_4;
      var tmp_5;
      if (keyKind instanceof PrimitiveKind) {
        tmp_5 = true;
      } else {
        tmp_5 = equals(keyKind, ENUM_getInstance());
      }
      if (tmp_5) {
        var tmp_6 = this.zv();
        // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
        // Inline function 'kotlinx.serialization.json.internal.cast' call
        var serialName_0 = descriptor.pi();
        if (!(currentObject instanceof JsonObject)) {
          var tmp_7 = getKClass(JsonObject).z8();
          var tmp_8 = getKClassFromExpression(currentObject).z8();
          var tmp$ret$3 = this.lt();
          throw JsonDecodingException_0(-1, 'Expected ' + tmp_7 + ', but had ' + tmp_8 + ' as the serialized body of ' + serialName_0 + ' at element: ' + tmp$ret$3, toString_0(currentObject));
        }
        tmp_4 = new JsonTreeMapDecoder(tmp_6, currentObject);
      } else {
        if (this_0.qu_1.lv_1) {
          var tmp_9 = this.zv();
          // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
          // Inline function 'kotlinx.serialization.json.internal.cast' call
          var serialName_1 = descriptor.pi();
          if (!(currentObject instanceof JsonArray)) {
            var tmp_10 = getKClass(JsonArray).z8();
            var tmp_11 = getKClassFromExpression(currentObject).z8();
            var tmp$ret$7 = this.lt();
            throw JsonDecodingException_0(-1, 'Expected ' + tmp_10 + ', but had ' + tmp_11 + ' as the serialized body of ' + serialName_1 + ' at element: ' + tmp$ret$7, toString_0(currentObject));
          }
          tmp_4 = new JsonTreeListDecoder(tmp_9, currentObject);
        } else {
          throw InvalidKeyKindException(keyDescriptor);
        }
      }
      tmp = tmp_4;
    } else {
      var tmp_12 = this.zv();
      // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
      // Inline function 'kotlinx.serialization.json.internal.cast' call
      var serialName_2 = descriptor.pi();
      if (!(currentObject instanceof JsonObject)) {
        var tmp_13 = getKClass(JsonObject).z8();
        var tmp_14 = getKClassFromExpression(currentObject).z8();
        var tmp$ret$12 = this.lt();
        throw JsonDecodingException_0(-1, 'Expected ' + tmp_13 + ', but had ' + tmp_14 + ' as the serialized body of ' + serialName_2 + ' at element: ' + tmp$ret$12, toString_0(currentObject));
      }
      tmp = new JsonTreeDecoder(tmp_12, currentObject, this.k10_1);
    }
  }
  return tmp;
};
protoOf(AbstractJsonTreeDecoder).qk = function (descriptor) {
};
protoOf(AbstractJsonTreeDecoder).bk = function () {
  var tmp = this.n10();
  return !(tmp instanceof JsonNull);
};
protoOf(AbstractJsonTreeDecoder).p10 = function (tag) {
  return !(this.o10(tag) === JsonNull_getInstance());
};
protoOf(AbstractJsonTreeDecoder).nt = function (tag) {
  return this.p10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).q10 = function (tag) {
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var value = this.o10(tag);
    if (!(value instanceof JsonPrimitive)) {
      var tmp = getKClass(JsonPrimitive).z8();
      var tmp_0 = getKClassFromExpression(value).z8();
      var tmp$ret$0 = this.m10(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'boolean' + ' at element: ' + tmp$ret$0, toString_0(value));
    }
    var literal = value;
    try {
      var tmp0_elvis_lhs = get_booleanOrNull(literal);
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        unparsedPrimitive(this, literal, 'boolean', tag);
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      tmp$ret$4 = tmp_1;
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        unparsedPrimitive(this, literal, 'boolean', tag);
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$4;
};
protoOf(AbstractJsonTreeDecoder).ot = function (tag) {
  return this.q10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).r10 = function (tag) {
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var value = this.o10(tag);
    if (!(value instanceof JsonPrimitive)) {
      var tmp = getKClass(JsonPrimitive).z8();
      var tmp_0 = getKClassFromExpression(value).z8();
      var tmp$ret$0 = this.m10(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'byte' + ' at element: ' + tmp$ret$0, toString_0(value));
    }
    var literal = value;
    try {
      var result = get_int(literal);
      var tmp0_elvis_lhs = (-128 <= result ? result <= 127 : false) ? toByte(result) : null;
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        unparsedPrimitive(this, literal, 'byte', tag);
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      tmp$ret$4 = tmp_1;
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        unparsedPrimitive(this, literal, 'byte', tag);
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$4;
};
protoOf(AbstractJsonTreeDecoder).pt = function (tag) {
  return this.r10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).s10 = function (tag) {
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var value = this.o10(tag);
    if (!(value instanceof JsonPrimitive)) {
      var tmp = getKClass(JsonPrimitive).z8();
      var tmp_0 = getKClassFromExpression(value).z8();
      var tmp$ret$0 = this.m10(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'short' + ' at element: ' + tmp$ret$0, toString_0(value));
    }
    var literal = value;
    try {
      var result = get_int(literal);
      var tmp0_elvis_lhs = (-32768 <= result ? result <= 32767 : false) ? toShort(result) : null;
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        unparsedPrimitive(this, literal, 'short', tag);
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      tmp$ret$4 = tmp_1;
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        unparsedPrimitive(this, literal, 'short', tag);
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$4;
};
protoOf(AbstractJsonTreeDecoder).qt = function (tag) {
  return this.s10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).t10 = function (tag) {
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var value = this.o10(tag);
    if (!(value instanceof JsonPrimitive)) {
      var tmp = getKClass(JsonPrimitive).z8();
      var tmp_0 = getKClassFromExpression(value).z8();
      var tmp$ret$0 = this.m10(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'int' + ' at element: ' + tmp$ret$0, toString_0(value));
    }
    var literal = value;
    try {
      var tmp0_elvis_lhs = get_int(literal);
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        unparsedPrimitive(this, literal, 'int', tag);
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      tmp$ret$4 = tmp_1;
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        unparsedPrimitive(this, literal, 'int', tag);
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$4;
};
protoOf(AbstractJsonTreeDecoder).rt = function (tag) {
  return this.t10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).u10 = function (tag) {
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var value = this.o10(tag);
    if (!(value instanceof JsonPrimitive)) {
      var tmp = getKClass(JsonPrimitive).z8();
      var tmp_0 = getKClassFromExpression(value).z8();
      var tmp$ret$0 = this.m10(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'long' + ' at element: ' + tmp$ret$0, toString_0(value));
    }
    var literal = value;
    try {
      var tmp0_elvis_lhs = get_long(literal);
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        unparsedPrimitive(this, literal, 'long', tag);
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      tmp$ret$4 = tmp_1;
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        unparsedPrimitive(this, literal, 'long', tag);
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$4;
};
protoOf(AbstractJsonTreeDecoder).st = function (tag) {
  return this.u10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).v10 = function (tag) {
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var value = this.o10(tag);
    if (!(value instanceof JsonPrimitive)) {
      var tmp = getKClass(JsonPrimitive).z8();
      var tmp_0 = getKClassFromExpression(value).z8();
      var tmp$ret$0 = this.m10(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'float' + ' at element: ' + tmp$ret$0, toString_0(value));
    }
    var literal = value;
    try {
      var tmp0_elvis_lhs = get_float(literal);
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        unparsedPrimitive(this, literal, 'float', tag);
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      tmp$ret$4 = tmp_1;
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        unparsedPrimitive(this, literal, 'float', tag);
      } else {
        throw $p;
      }
    }
  }
  var result = tmp$ret$4;
  var specialFp = this.zv().qu_1.sv_1;
  if (specialFp || isFinite(result))
    return result;
  throw InvalidFloatingPointDecoded(result, tag, toString_0(this.n10()));
};
protoOf(AbstractJsonTreeDecoder).tt = function (tag) {
  return this.v10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).w10 = function (tag) {
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var value = this.o10(tag);
    if (!(value instanceof JsonPrimitive)) {
      var tmp = getKClass(JsonPrimitive).z8();
      var tmp_0 = getKClassFromExpression(value).z8();
      var tmp$ret$0 = this.m10(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'double' + ' at element: ' + tmp$ret$0, toString_0(value));
    }
    var literal = value;
    try {
      var tmp0_elvis_lhs = get_double(literal);
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        unparsedPrimitive(this, literal, 'double', tag);
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      tmp$ret$4 = tmp_1;
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        unparsedPrimitive(this, literal, 'double', tag);
      } else {
        throw $p;
      }
    }
  }
  var result = tmp$ret$4;
  var specialFp = this.zv().qu_1.sv_1;
  if (specialFp || isFinite_0(result))
    return result;
  throw InvalidFloatingPointDecoded(result, tag, toString_0(this.n10()));
};
protoOf(AbstractJsonTreeDecoder).ut = function (tag) {
  return this.w10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).x10 = function (tag) {
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var value = this.o10(tag);
    if (!(value instanceof JsonPrimitive)) {
      var tmp = getKClass(JsonPrimitive).z8();
      var tmp_0 = getKClassFromExpression(value).z8();
      var tmp$ret$0 = this.m10(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'char' + ' at element: ' + tmp$ret$0, toString_0(value));
    }
    var literal = value;
    try {
      var tmp0_elvis_lhs = new Char(single(literal.ew()));
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        unparsedPrimitive(this, literal, 'char', tag);
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      tmp$ret$4 = tmp_1.e1_1;
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        unparsedPrimitive(this, literal, 'char', tag);
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$4;
};
protoOf(AbstractJsonTreeDecoder).vt = function (tag) {
  return this.x10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).y10 = function (tag) {
  // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
  // Inline function 'kotlinx.serialization.json.internal.cast' call
  var value = this.o10(tag);
  if (!(value instanceof JsonPrimitive)) {
    var tmp = getKClass(JsonPrimitive).z8();
    var tmp_0 = getKClassFromExpression(value).z8();
    var tmp$ret$0 = this.m10(tag);
    throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'string' + ' at element: ' + tmp$ret$0, toString_0(value));
  }
  var value_0 = value;
  if (!(value_0 instanceof JsonLiteral))
    throw JsonDecodingException_0(-1, "Expected string value for a non-null key '" + tag + "', got null literal instead at element: " + this.m10(tag), toString_0(this.n10()));
  if (!value_0.kw_1 && !this.zv().qu_1.kv_1) {
    throw JsonDecodingException_0(-1, "String literal for key '" + tag + "' should be quoted at element: " + this.m10(tag) + ".\nUse 'isLenient = true' in 'Json {}' builder to accept non-compliant JSON.", toString_0(this.n10()));
  }
  return value_0.mw_1;
};
protoOf(AbstractJsonTreeDecoder).wt = function (tag) {
  return this.y10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).z10 = function (tag, inlineDescriptor) {
  var tmp;
  if (get_isUnsignedNumber(inlineDescriptor)) {
    var tmp_0 = this.zv();
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    var tmp1 = this.o10(tag);
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var serialName = inlineDescriptor.pi();
    if (!(tmp1 instanceof JsonPrimitive)) {
      var tmp_1 = getKClass(JsonPrimitive).z8();
      var tmp_2 = getKClassFromExpression(tmp1).z8();
      var tmp$ret$0 = this.m10(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp_1 + ', but had ' + tmp_2 + ' as the serialized body of ' + serialName + ' at element: ' + tmp$ret$0, toString_0(tmp1));
    }
    var lexer = StringJsonLexer_0(tmp_0, tmp1.ew());
    tmp = new JsonDecoderForUnsignedTypes(lexer, this.zv());
  } else {
    tmp = protoOf(NamedValueDecoder).xt.call(this, tag, inlineDescriptor);
  }
  return tmp;
};
protoOf(AbstractJsonTreeDecoder).xt = function (tag, inlineDescriptor) {
  return this.z10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE(), inlineDescriptor);
};
protoOf(AbstractJsonTreeDecoder).mk = function (descriptor) {
  return !(this.jt() == null) ? protoOf(NamedValueDecoder).mk.call(this, descriptor) : (new JsonPrimitiveDecoder(this.zv(), this.t1(), this.k10_1)).mk(descriptor);
};
function coerceInputValue_0($this, descriptor, index, tag) {
  var tmp0 = $this.zv();
  var tmp$ret$1;
  $l$block_2: {
    // Inline function 'kotlinx.serialization.json.internal.tryCoerceValue' call
    var isOptional = descriptor.zi(index);
    var elementDescriptor = descriptor.yi(index);
    var tmp;
    if (isOptional && !elementDescriptor.ri()) {
      var tmp_0 = $this.o10(tag);
      tmp = tmp_0 instanceof JsonNull;
    } else {
      tmp = false;
    }
    if (tmp) {
      tmp$ret$1 = true;
      break $l$block_2;
    }
    if (equals(elementDescriptor.qi(), ENUM_getInstance())) {
      var tmp_1;
      if (elementDescriptor.ri()) {
        var tmp_2 = $this.o10(tag);
        tmp_1 = tmp_2 instanceof JsonNull;
      } else {
        tmp_1 = false;
      }
      if (tmp_1) {
        tmp$ret$1 = false;
        break $l$block_2;
      }
      var tmp_3 = $this.o10(tag);
      var tmp0_safe_receiver = tmp_3 instanceof JsonPrimitive ? tmp_3 : null;
      var tmp0_elvis_lhs = tmp0_safe_receiver == null ? null : get_contentOrNull(tmp0_safe_receiver);
      var tmp_4;
      if (tmp0_elvis_lhs == null) {
        tmp$ret$1 = false;
        break $l$block_2;
      } else {
        tmp_4 = tmp0_elvis_lhs;
      }
      var enumValue = tmp_4;
      var enumIndex = getJsonNameIndex(elementDescriptor, tmp0, enumValue);
      var coerceToNull = !tmp0.qu_1.nv_1 && elementDescriptor.ri();
      if (enumIndex === -3 && (isOptional || coerceToNull)) {
        tmp$ret$1 = true;
        break $l$block_2;
      }
    }
    tmp$ret$1 = false;
  }
  return tmp$ret$1;
}
function absenceIsNull($this, descriptor, index) {
  $this.j11_1 = (!$this.zv().qu_1.nv_1 && !descriptor.zi(index) && descriptor.yi(index).ri());
  return $this.j11_1;
}
function JsonTreeDecoder(json, value, polymorphicDiscriminator, polyDescriptor) {
  polymorphicDiscriminator = polymorphicDiscriminator === VOID ? null : polymorphicDiscriminator;
  polyDescriptor = polyDescriptor === VOID ? null : polyDescriptor;
  AbstractJsonTreeDecoder.call(this, json, value, polymorphicDiscriminator);
  this.g11_1 = value;
  this.h11_1 = polyDescriptor;
  this.i11_1 = 0;
  this.j11_1 = false;
}
protoOf(JsonTreeDecoder).t1 = function () {
  return this.g11_1;
};
protoOf(JsonTreeDecoder).el = function (descriptor) {
  while (this.i11_1 < descriptor.ti()) {
    var _unary__edvuaz = this.i11_1;
    this.i11_1 = _unary__edvuaz + 1 | 0;
    var name = this.et(descriptor, _unary__edvuaz);
    var index = this.i11_1 - 1 | 0;
    this.j11_1 = false;
    var tmp;
    var tmp_0;
    // Inline function 'kotlin.collections.contains' call
    // Inline function 'kotlin.collections.containsKey' call
    var this_0 = this.t1();
    if ((isInterface(this_0, KtMap) ? this_0 : THROW_CCE()).u1(name)) {
      tmp_0 = true;
    } else {
      tmp_0 = absenceIsNull(this, descriptor, index);
    }
    if (tmp_0) {
      tmp = !this.l10_1.pv_1 || !coerceInputValue_0(this, descriptor, index, name);
    } else {
      tmp = false;
    }
    if (tmp) {
      return index;
    }
  }
  return -1;
};
protoOf(JsonTreeDecoder).bk = function () {
  return !this.j11_1 && protoOf(AbstractJsonTreeDecoder).bk.call(this);
};
protoOf(JsonTreeDecoder).ft = function (descriptor, index) {
  var strategy = namingStrategy(descriptor, this.zv());
  var baseName = descriptor.vi(index);
  if (strategy == null) {
    if (!this.l10_1.tv_1)
      return baseName;
    if (this.t1().x1().p(baseName))
      return baseName;
  }
  var deserializationNamesMap_0 = deserializationNamesMap(this.zv(), descriptor);
  // Inline function 'kotlin.collections.find' call
  var tmp0 = this.t1().x1();
  var tmp$ret$1;
  $l$block: {
    // Inline function 'kotlin.collections.firstOrNull' call
    var _iterator__ex2g4s = tmp0.f();
    while (_iterator__ex2g4s.g()) {
      var element = _iterator__ex2g4s.h();
      if (deserializationNamesMap_0.w1(element) === index) {
        tmp$ret$1 = element;
        break $l$block;
      }
    }
    tmp$ret$1 = null;
  }
  var tmp0_safe_receiver = tmp$ret$1;
  if (tmp0_safe_receiver == null)
    null;
  else {
    // Inline function 'kotlin.let' call
    return tmp0_safe_receiver;
  }
  var fallbackName = strategy == null ? null : strategy.mx(descriptor, index, baseName);
  return fallbackName == null ? baseName : fallbackName;
};
protoOf(JsonTreeDecoder).o10 = function (tag) {
  return getValue(this.t1(), tag);
};
protoOf(JsonTreeDecoder).pk = function (descriptor) {
  if (descriptor === this.h11_1) {
    var tmp = this.zv();
    var tmp1 = this.n10();
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var serialName = this.h11_1.pi();
    if (!(tmp1 instanceof JsonObject)) {
      var tmp_0 = getKClass(JsonObject).z8();
      var tmp_1 = getKClassFromExpression(tmp1).z8();
      var tmp$ret$0 = this.lt();
      throw JsonDecodingException_0(-1, 'Expected ' + tmp_0 + ', but had ' + tmp_1 + ' as the serialized body of ' + serialName + ' at element: ' + tmp$ret$0, toString_0(tmp1));
    }
    return new JsonTreeDecoder(tmp, tmp1, this.k10_1, this.h11_1);
  }
  return protoOf(AbstractJsonTreeDecoder).pk.call(this, descriptor);
};
protoOf(JsonTreeDecoder).qk = function (descriptor) {
  var tmp;
  if (this.l10_1.jv_1) {
    tmp = true;
  } else {
    var tmp_0 = descriptor.qi();
    tmp = tmp_0 instanceof PolymorphicKind;
  }
  if (tmp)
    return Unit_instance;
  var strategy = namingStrategy(descriptor, this.zv());
  var tmp_1;
  if (strategy == null && !this.l10_1.tv_1) {
    tmp_1 = jsonCachedSerialNames(descriptor);
  } else if (!(strategy == null)) {
    tmp_1 = deserializationNamesMap(this.zv(), descriptor).x1();
  } else {
    var tmp_2 = jsonCachedSerialNames(descriptor);
    var tmp0_safe_receiver = get_schemaCache(this.zv()).nz(descriptor, get_JsonDeserializationNamesKey());
    // Inline function 'kotlin.collections.orEmpty' call
    var tmp0_elvis_lhs = tmp0_safe_receiver == null ? null : tmp0_safe_receiver.x1();
    var tmp$ret$0 = tmp0_elvis_lhs == null ? emptySet() : tmp0_elvis_lhs;
    tmp_1 = plus_0(tmp_2, tmp$ret$0);
  }
  var names = tmp_1;
  var _iterator__ex2g4s = this.t1().x1().f();
  while (_iterator__ex2g4s.g()) {
    var key = _iterator__ex2g4s.h();
    if (!names.p(key) && !(key === this.k10_1)) {
      throw UnknownKeyException(key, this.t1().toString());
    }
  }
};
function JsonTreeListDecoder(json, value) {
  AbstractJsonTreeDecoder.call(this, json, value);
  this.q11_1 = value;
  this.r11_1 = this.q11_1.i();
  this.s11_1 = -1;
}
protoOf(JsonTreeListDecoder).t1 = function () {
  return this.q11_1;
};
protoOf(JsonTreeListDecoder).ft = function (descriptor, index) {
  return index.toString();
};
protoOf(JsonTreeListDecoder).o10 = function (tag) {
  return this.q11_1.j(toInt(tag));
};
protoOf(JsonTreeListDecoder).el = function (descriptor) {
  while (this.s11_1 < (this.r11_1 - 1 | 0)) {
    this.s11_1 = this.s11_1 + 1 | 0;
    return this.s11_1;
  }
  return -1;
};
function JsonPrimitiveDecoder(json, value, polymorphicDiscriminator) {
  polymorphicDiscriminator = polymorphicDiscriminator === VOID ? null : polymorphicDiscriminator;
  AbstractJsonTreeDecoder.call(this, json, value, polymorphicDiscriminator);
  this.z11_1 = value;
  this.yt('primitive');
}
protoOf(JsonPrimitiveDecoder).t1 = function () {
  return this.z11_1;
};
protoOf(JsonPrimitiveDecoder).el = function (descriptor) {
  return 0;
};
protoOf(JsonPrimitiveDecoder).o10 = function (tag) {
  // Inline function 'kotlin.require' call
  if (!(tag === 'primitive')) {
    var message = "This input can only handle primitives with 'primitive' tag";
    throw IllegalArgumentException_init_$Create$(toString_0(message));
  }
  return this.z11_1;
};
function JsonTreeMapDecoder(json, value) {
  JsonTreeDecoder.call(this, json, value);
  this.k12_1 = value;
  this.l12_1 = toList(this.k12_1.x1());
  this.m12_1 = imul(this.l12_1.i(), 2);
  this.n12_1 = -1;
}
protoOf(JsonTreeMapDecoder).t1 = function () {
  return this.k12_1;
};
protoOf(JsonTreeMapDecoder).ft = function (descriptor, index) {
  var i = index / 2 | 0;
  return this.l12_1.j(i);
};
protoOf(JsonTreeMapDecoder).el = function (descriptor) {
  while (this.n12_1 < (this.m12_1 - 1 | 0)) {
    this.n12_1 = this.n12_1 + 1 | 0;
    return this.n12_1;
  }
  return -1;
};
protoOf(JsonTreeMapDecoder).o10 = function (tag) {
  return (this.n12_1 % 2 | 0) === 0 ? JsonPrimitive_0(tag) : getValue(this.k12_1, tag);
};
protoOf(JsonTreeMapDecoder).qk = function (descriptor) {
};
function readPolymorphicJson(_this__u8e3s4, discriminator, element, deserializer) {
  return (new JsonTreeDecoder(_this__u8e3s4, element, discriminator, deserializer.hi())).ok(deserializer);
}
var WriteMode_OBJ_instance;
var WriteMode_LIST_instance;
var WriteMode_MAP_instance;
var WriteMode_POLY_OBJ_instance;
var WriteMode_entriesInitialized;
function WriteMode_initEntries() {
  if (WriteMode_entriesInitialized)
    return Unit_instance;
  WriteMode_entriesInitialized = true;
  WriteMode_OBJ_instance = new WriteMode('OBJ', 0, _Char___init__impl__6a9atx(123), _Char___init__impl__6a9atx(125));
  WriteMode_LIST_instance = new WriteMode('LIST', 1, _Char___init__impl__6a9atx(91), _Char___init__impl__6a9atx(93));
  WriteMode_MAP_instance = new WriteMode('MAP', 2, _Char___init__impl__6a9atx(123), _Char___init__impl__6a9atx(125));
  WriteMode_POLY_OBJ_instance = new WriteMode('POLY_OBJ', 3, _Char___init__impl__6a9atx(91), _Char___init__impl__6a9atx(93));
}
function WriteMode(name, ordinal, begin, end) {
  Enum.call(this, name, ordinal);
  this.a10_1 = begin;
  this.b10_1 = end;
}
function switchMode(_this__u8e3s4, desc) {
  var tmp0_subject = desc.qi();
  var tmp;
  if (tmp0_subject instanceof PolymorphicKind) {
    tmp = WriteMode_POLY_OBJ_getInstance();
  } else {
    if (equals(tmp0_subject, LIST_getInstance())) {
      tmp = WriteMode_LIST_getInstance();
    } else {
      if (equals(tmp0_subject, MAP_getInstance())) {
        // Inline function 'kotlinx.serialization.json.internal.selectMapMode' call
        var keyDescriptor = carrierDescriptor(desc.yi(0), _this__u8e3s4.cl());
        var keyKind = keyDescriptor.qi();
        var tmp_0;
        var tmp_1;
        if (keyKind instanceof PrimitiveKind) {
          tmp_1 = true;
        } else {
          tmp_1 = equals(keyKind, ENUM_getInstance());
        }
        if (tmp_1) {
          tmp_0 = WriteMode_MAP_getInstance();
        } else {
          if (_this__u8e3s4.qu_1.lv_1) {
            tmp_0 = WriteMode_LIST_getInstance();
          } else {
            throw InvalidKeyKindException(keyDescriptor);
          }
        }
        tmp = tmp_0;
      } else {
        tmp = WriteMode_OBJ_getInstance();
      }
    }
  }
  return tmp;
}
function carrierDescriptor(_this__u8e3s4, module_0) {
  var tmp;
  if (equals(_this__u8e3s4.qi(), CONTEXTUAL_getInstance())) {
    var tmp0_safe_receiver = getContextualDescriptor(module_0, _this__u8e3s4);
    var tmp1_elvis_lhs = tmp0_safe_receiver == null ? null : carrierDescriptor(tmp0_safe_receiver, module_0);
    tmp = tmp1_elvis_lhs == null ? _this__u8e3s4 : tmp1_elvis_lhs;
  } else if (_this__u8e3s4.si()) {
    tmp = carrierDescriptor(_this__u8e3s4.yi(0), module_0);
  } else {
    tmp = _this__u8e3s4;
  }
  return tmp;
}
function WriteMode_OBJ_getInstance() {
  WriteMode_initEntries();
  return WriteMode_OBJ_instance;
}
function WriteMode_LIST_getInstance() {
  WriteMode_initEntries();
  return WriteMode_LIST_instance;
}
function WriteMode_MAP_getInstance() {
  WriteMode_initEntries();
  return WriteMode_MAP_instance;
}
function WriteMode_POLY_OBJ_getInstance() {
  WriteMode_initEntries();
  return WriteMode_POLY_OBJ_instance;
}
function appendEscape($this, lastPosition, current) {
  $this.o12(lastPosition, current);
  return appendEsc($this, current + 1 | 0);
}
function decodedString($this, lastPosition, currentPosition) {
  $this.o12(lastPosition, currentPosition);
  var result = $this.gv_1.toString();
  $this.gv_1.ja(0);
  return result;
}
function takePeeked($this) {
  // Inline function 'kotlin.also' call
  var this_0 = ensureNotNull($this.fv_1);
  $this.fv_1 = null;
  return this_0;
}
function wasUnquotedString($this) {
  return !(charSequenceGet($this.p12(), $this.dv_1 - 1 | 0) === _Char___init__impl__6a9atx(34));
}
function appendEsc($this, startPosition) {
  var currentPosition = startPosition;
  currentPosition = $this.q12(currentPosition);
  if (currentPosition === -1) {
    $this.ix('Expected escape sequence to continue, got EOF');
  }
  var tmp = $this.p12();
  var _unary__edvuaz = currentPosition;
  currentPosition = _unary__edvuaz + 1 | 0;
  var currentChar = charSequenceGet(tmp, _unary__edvuaz);
  if (currentChar === _Char___init__impl__6a9atx(117)) {
    return appendHex($this, $this.p12(), currentPosition);
  }
  // Inline function 'kotlin.code' call
  var tmp$ret$0 = Char__toInt_impl_vasixd(currentChar);
  var c = escapeToChar(tmp$ret$0);
  if (c === _Char___init__impl__6a9atx(0)) {
    $this.ix("Invalid escaped char '" + toString_1(currentChar) + "'");
  }
  $this.gv_1.p7(c);
  return currentPosition;
}
function appendHex($this, source, startPos) {
  if ((startPos + 4 | 0) >= charSequenceLength(source)) {
    $this.dv_1 = startPos;
    $this.r12();
    if (($this.dv_1 + 4 | 0) >= charSequenceLength(source)) {
      $this.ix('Unexpected EOF during unicode escape');
    }
    return appendHex($this, source, $this.dv_1);
  }
  $this.gv_1.p7(numberToChar((((fromHexChar($this, source, startPos) << 12) + (fromHexChar($this, source, startPos + 1 | 0) << 8) | 0) + (fromHexChar($this, source, startPos + 2 | 0) << 4) | 0) + fromHexChar($this, source, startPos + 3 | 0) | 0));
  return startPos + 4 | 0;
}
function fromHexChar($this, source, currentPosition) {
  var character = charSequenceGet(source, currentPosition);
  var tmp;
  if (_Char___init__impl__6a9atx(48) <= character ? character <= _Char___init__impl__6a9atx(57) : false) {
    // Inline function 'kotlin.code' call
    var tmp_0 = Char__toInt_impl_vasixd(character);
    // Inline function 'kotlin.code' call
    var this_0 = _Char___init__impl__6a9atx(48);
    tmp = tmp_0 - Char__toInt_impl_vasixd(this_0) | 0;
  } else if (_Char___init__impl__6a9atx(97) <= character ? character <= _Char___init__impl__6a9atx(102) : false) {
    // Inline function 'kotlin.code' call
    var tmp_1 = Char__toInt_impl_vasixd(character);
    // Inline function 'kotlin.code' call
    var this_1 = _Char___init__impl__6a9atx(97);
    tmp = (tmp_1 - Char__toInt_impl_vasixd(this_1) | 0) + 10 | 0;
  } else if (_Char___init__impl__6a9atx(65) <= character ? character <= _Char___init__impl__6a9atx(70) : false) {
    // Inline function 'kotlin.code' call
    var tmp_2 = Char__toInt_impl_vasixd(character);
    // Inline function 'kotlin.code' call
    var this_2 = _Char___init__impl__6a9atx(65);
    tmp = (tmp_2 - Char__toInt_impl_vasixd(this_2) | 0) + 10 | 0;
  } else {
    $this.ix("Invalid toHexChar char '" + toString_1(character) + "' in unicode escape");
  }
  return tmp;
}
function consumeBoolean2($this, start) {
  var current = $this.q12(start);
  if (current >= charSequenceLength($this.p12()) || current === -1) {
    $this.ix('EOF');
  }
  var tmp = $this.p12();
  var _unary__edvuaz = current;
  current = _unary__edvuaz + 1 | 0;
  // Inline function 'kotlin.code' call
  var this_0 = charSequenceGet(tmp, _unary__edvuaz);
  var tmp0_subject = Char__toInt_impl_vasixd(this_0) | 32;
  var tmp_0;
  // Inline function 'kotlin.code' call
  var this_1 = _Char___init__impl__6a9atx(116);
  if (tmp0_subject === Char__toInt_impl_vasixd(this_1)) {
    consumeBooleanLiteral($this, 'rue', current);
    tmp_0 = true;
  } else {
    // Inline function 'kotlin.code' call
    var this_2 = _Char___init__impl__6a9atx(102);
    if (tmp0_subject === Char__toInt_impl_vasixd(this_2)) {
      consumeBooleanLiteral($this, 'alse', current);
      tmp_0 = false;
    } else {
      $this.ix("Expected valid boolean literal prefix, but had '" + $this.ey() + "'");
    }
  }
  return tmp_0;
}
function consumeBooleanLiteral($this, literalSuffix, current) {
  if ((charSequenceLength($this.p12()) - current | 0) < literalSuffix.length) {
    $this.ix('Unexpected end of boolean literal');
  }
  var inductionVariable = 0;
  var last = charSequenceLength(literalSuffix) - 1 | 0;
  if (inductionVariable <= last)
    do {
      var i = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      var expected = charSequenceGet(literalSuffix, i);
      var actual = charSequenceGet($this.p12(), current + i | 0);
      // Inline function 'kotlin.code' call
      var tmp = Char__toInt_impl_vasixd(expected);
      // Inline function 'kotlin.code' call
      if (!(tmp === (Char__toInt_impl_vasixd(actual) | 32))) {
        $this.ix("Expected valid boolean literal prefix, but had '" + $this.ey() + "'");
      }
    }
     while (inductionVariable <= last);
  $this.dv_1 = current + literalSuffix.length | 0;
}
function consumeNumericLiteral$calculateExponent(exponentAccumulator, isExponentPositive) {
  var tmp;
  switch (isExponentPositive) {
    case false:
      // Inline function 'kotlin.math.pow' call

      var x = -exponentAccumulator.z2();
      tmp = Math.pow(10.0, x);
      break;
    case true:
      // Inline function 'kotlin.math.pow' call

      var x_0 = exponentAccumulator.z2();
      tmp = Math.pow(10.0, x_0);
      break;
    default:
      noWhenBranchMatchedException();
      break;
  }
  return tmp;
}
function AbstractJsonLexer() {
  this.dv_1 = 0;
  this.ev_1 = new JsonPath();
  this.fv_1 = null;
  this.gv_1 = StringBuilder_init_$Create$();
}
protoOf(AbstractJsonLexer).r12 = function () {
};
protoOf(AbstractJsonLexer).qz = function () {
  var current = this.s12();
  var source = this.p12();
  if (current >= charSequenceLength(source) || current === -1)
    return false;
  if (charSequenceGet(source, current) === _Char___init__impl__6a9atx(44)) {
    this.dv_1 = this.dv_1 + 1 | 0;
    return true;
  }
  return false;
};
protoOf(AbstractJsonLexer).t12 = function (c) {
  return c === _Char___init__impl__6a9atx(125) || c === _Char___init__impl__6a9atx(93) || (c === _Char___init__impl__6a9atx(58) || c === _Char___init__impl__6a9atx(44)) ? false : true;
};
protoOf(AbstractJsonLexer).hv = function () {
  var nextToken = this.gy();
  if (!(nextToken === 10)) {
    this.ix('Expected EOF after parsing, but had ' + toString_1(charSequenceGet(this.p12(), this.dv_1 - 1 | 0)) + ' instead');
  }
};
protoOf(AbstractJsonLexer).ay = function (expected) {
  var token = this.gy();
  if (!(token === expected)) {
    this.u12(expected);
  }
  return token;
};
protoOf(AbstractJsonLexer).v12 = function (expected) {
  if (this.dv_1 > 0 && expected === _Char___init__impl__6a9atx(34)) {
    var tmp$ret$1;
    $l$block: {
      // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.withPositionRollback' call
      var snapshot = this.dv_1;
      try {
        this.dv_1 = this.dv_1 - 1 | 0;
        tmp$ret$1 = this.ey();
        break $l$block;
      }finally {
        this.dv_1 = snapshot;
      }
    }
    var inputLiteral = tmp$ret$1;
    if (inputLiteral === 'null') {
      this.hx("Expected string literal but 'null' literal was found", this.dv_1 - 1 | 0, "Use 'coerceInputValues = true' in 'Json {}' builder to coerce nulls if property has a default value.");
    }
  }
  this.u12(charToTokenClass(expected));
};
protoOf(AbstractJsonLexer).w12 = function (expectedToken, wasConsumed) {
  var expected = tokenDescription(expectedToken);
  var position = wasConsumed ? this.dv_1 - 1 | 0 : this.dv_1;
  var s = this.dv_1 === charSequenceLength(this.p12()) || position < 0 ? 'EOF' : toString_1(charSequenceGet(this.p12(), position));
  this.ix('Expected ' + expected + ", but had '" + s + "' instead", position);
};
protoOf(AbstractJsonLexer).u12 = function (expectedToken, wasConsumed, $super) {
  wasConsumed = wasConsumed === VOID ? true : wasConsumed;
  return $super === VOID ? this.w12(expectedToken, wasConsumed) : $super.w12.call(this, expectedToken, wasConsumed);
};
protoOf(AbstractJsonLexer).by = function () {
  var source = this.p12();
  var cpos = this.dv_1;
  $l$loop_0: while (true) {
    cpos = this.q12(cpos);
    if (cpos === -1)
      break $l$loop_0;
    var ch = charSequenceGet(source, cpos);
    if (ch === _Char___init__impl__6a9atx(32) || ch === _Char___init__impl__6a9atx(10) || ch === _Char___init__impl__6a9atx(13) || ch === _Char___init__impl__6a9atx(9)) {
      cpos = cpos + 1 | 0;
      continue $l$loop_0;
    }
    this.dv_1 = cpos;
    return charToTokenClass(ch);
  }
  this.dv_1 = cpos;
  return 10;
};
protoOf(AbstractJsonLexer).rz = function (doConsume) {
  var current = this.s12();
  current = this.q12(current);
  var len = charSequenceLength(this.p12()) - current | 0;
  if (len < 4 || current === -1)
    return false;
  var inductionVariable = 0;
  if (inductionVariable <= 3)
    do {
      var i = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      if (!(charSequenceGet('null', i) === charSequenceGet(this.p12(), current + i | 0)))
        return false;
    }
     while (inductionVariable <= 3);
  if (len > 4 && charToTokenClass(charSequenceGet(this.p12(), current + 4 | 0)) === 0)
    return false;
  if (doConsume) {
    this.dv_1 = current + 4 | 0;
  }
  return true;
};
protoOf(AbstractJsonLexer).c10 = function (doConsume, $super) {
  doConsume = doConsume === VOID ? true : doConsume;
  return $super === VOID ? this.rz(doConsume) : $super.rz.call(this, doConsume);
};
protoOf(AbstractJsonLexer).sz = function (isLenient) {
  var token = this.by();
  var tmp;
  if (isLenient) {
    if (!(token === 1) && !(token === 0))
      return null;
    tmp = this.ey();
  } else {
    if (!(token === 1))
      return null;
    tmp = this.dy();
  }
  var string = tmp;
  this.fv_1 = string;
  return string;
};
protoOf(AbstractJsonLexer).x12 = function () {
  this.fv_1 = null;
};
protoOf(AbstractJsonLexer).y12 = function (startPos, endPos) {
  // Inline function 'kotlin.text.substring' call
  var this_0 = this.p12();
  return toString_0(charSequenceSubSequence(this_0, startPos, endPos));
};
protoOf(AbstractJsonLexer).dy = function () {
  if (!(this.fv_1 == null)) {
    return takePeeked(this);
  }
  return this.vz();
};
protoOf(AbstractJsonLexer).consumeString2 = function (source, startPosition, current) {
  var currentPosition = current;
  var lastPosition = startPosition;
  var char = charSequenceGet(source, currentPosition);
  var usedAppend = false;
  while (!(char === _Char___init__impl__6a9atx(34))) {
    if (char === _Char___init__impl__6a9atx(92)) {
      usedAppend = true;
      currentPosition = this.q12(appendEscape(this, lastPosition, currentPosition));
      if (currentPosition === -1) {
        this.ix('Unexpected EOF', currentPosition);
      }
      lastPosition = currentPosition;
    } else {
      currentPosition = currentPosition + 1 | 0;
      if (currentPosition >= charSequenceLength(source)) {
        usedAppend = true;
        this.o12(lastPosition, currentPosition);
        currentPosition = this.q12(currentPosition);
        if (currentPosition === -1) {
          this.ix('Unexpected EOF', currentPosition);
        }
        lastPosition = currentPosition;
      }
    }
    char = charSequenceGet(source, currentPosition);
  }
  var tmp;
  if (!usedAppend) {
    tmp = this.y12(lastPosition, currentPosition);
  } else {
    tmp = decodedString(this, lastPosition, currentPosition);
  }
  var string = tmp;
  this.dv_1 = currentPosition + 1 | 0;
  return string;
};
protoOf(AbstractJsonLexer).wz = function () {
  var result = this.ey();
  if (result === 'null' && wasUnquotedString(this)) {
    this.ix("Unexpected 'null' value instead of string literal");
  }
  return result;
};
protoOf(AbstractJsonLexer).ey = function () {
  if (!(this.fv_1 == null)) {
    return takePeeked(this);
  }
  var current = this.s12();
  if (current >= charSequenceLength(this.p12()) || current === -1) {
    this.ix('EOF', current);
  }
  var token = charToTokenClass(charSequenceGet(this.p12(), current));
  if (token === 1) {
    return this.dy();
  }
  if (!(token === 0)) {
    this.ix('Expected beginning of the string, but got ' + toString_1(charSequenceGet(this.p12(), current)));
  }
  var usedAppend = false;
  while (charToTokenClass(charSequenceGet(this.p12(), current)) === 0) {
    current = current + 1 | 0;
    if (current >= charSequenceLength(this.p12())) {
      usedAppend = true;
      this.o12(this.dv_1, current);
      var eof = this.q12(current);
      if (eof === -1) {
        this.dv_1 = current;
        return decodedString(this, 0, 0);
      } else {
        current = eof;
      }
    }
  }
  var tmp;
  if (!usedAppend) {
    tmp = this.y12(this.dv_1, current);
  } else {
    tmp = decodedString(this, this.dv_1, current);
  }
  var result = tmp;
  this.dv_1 = current;
  return result;
};
protoOf(AbstractJsonLexer).o12 = function (fromIndex, toIndex) {
  this.gv_1.da(this.p12(), fromIndex, toIndex);
};
protoOf(AbstractJsonLexer).uz = function (allowLenientStrings) {
  // Inline function 'kotlin.collections.mutableListOf' call
  var tokenStack = ArrayList_init_$Create$();
  var lastToken = this.by();
  if (!(lastToken === 8) && !(lastToken === 6)) {
    this.ey();
    return Unit_instance;
  }
  $l$loop: while (true) {
    lastToken = this.by();
    if (lastToken === 1) {
      if (allowLenientStrings)
        this.ey();
      else
        this.vz();
      continue $l$loop;
    }
    var tmp0_subject = lastToken;
    if (tmp0_subject === 8 || tmp0_subject === 6) {
      tokenStack.d(lastToken);
    } else if (tmp0_subject === 9) {
      if (!(last(tokenStack) === 8))
        throw JsonDecodingException_0(this.dv_1, 'found ] instead of } at path: ' + this.ev_1.toString(), this.p12());
      removeLast(tokenStack);
    } else if (tmp0_subject === 7) {
      if (!(last(tokenStack) === 6))
        throw JsonDecodingException_0(this.dv_1, 'found } instead of ] at path: ' + this.ev_1.toString(), this.p12());
      removeLast(tokenStack);
    } else if (tmp0_subject === 10) {
      this.ix('Unexpected end of input due to malformed JSON during ignoring unknown keys');
    }
    this.gy();
    if (tokenStack.i() === 0)
      return Unit_instance;
  }
};
protoOf(AbstractJsonLexer).toString = function () {
  return "JsonReader(source='" + toString_0(this.p12()) + "', currentPosition=" + this.dv_1 + ')';
};
protoOf(AbstractJsonLexer).tz = function (key) {
  var processed = this.y12(0, this.dv_1);
  var lastIndexOf_0 = lastIndexOf(processed, key);
  this.hx("Encountered an unknown key '" + key + "'", lastIndexOf_0, "Use 'ignoreUnknownKeys = true' in 'Json {}' builder to ignore unknown keys.");
};
protoOf(AbstractJsonLexer).hx = function (message, position, hint) {
  var tmp;
  // Inline function 'kotlin.text.isEmpty' call
  if (charSequenceLength(hint) === 0) {
    tmp = '';
  } else {
    tmp = '\n' + hint;
  }
  var hintMessage = tmp;
  throw JsonDecodingException_0(position, message + ' at path: ' + this.ev_1.vx() + hintMessage, this.p12());
};
protoOf(AbstractJsonLexer).ix = function (message, position, hint, $super) {
  position = position === VOID ? this.dv_1 : position;
  hint = hint === VOID ? '' : hint;
  return $super === VOID ? this.hx(message, position, hint) : $super.hx.call(this, message, position, hint);
};
protoOf(AbstractJsonLexer).iw = function () {
  var current = this.s12();
  current = this.q12(current);
  if (current >= charSequenceLength(this.p12()) || current === -1) {
    this.ix('EOF');
  }
  var tmp;
  if (charSequenceGet(this.p12(), current) === _Char___init__impl__6a9atx(34)) {
    current = current + 1 | 0;
    if (current === charSequenceLength(this.p12())) {
      this.ix('EOF');
    }
    tmp = true;
  } else {
    tmp = false;
  }
  var hasQuotation = tmp;
  var accumulator = new Long(0, 0);
  var exponentAccumulator = new Long(0, 0);
  var isNegative = false;
  var isExponentPositive = false;
  var hasExponent = false;
  var start = current;
  $l$loop_4: while (!(current === charSequenceLength(this.p12()))) {
    var ch = charSequenceGet(this.p12(), current);
    if ((ch === _Char___init__impl__6a9atx(101) || ch === _Char___init__impl__6a9atx(69)) && !hasExponent) {
      if (current === start) {
        this.ix('Unexpected symbol ' + toString_1(ch) + ' in numeric literal');
      }
      isExponentPositive = true;
      hasExponent = true;
      current = current + 1 | 0;
      continue $l$loop_4;
    }
    if (ch === _Char___init__impl__6a9atx(45) && hasExponent) {
      if (current === start) {
        this.ix("Unexpected symbol '-' in numeric literal");
      }
      isExponentPositive = false;
      current = current + 1 | 0;
      continue $l$loop_4;
    }
    if (ch === _Char___init__impl__6a9atx(43) && hasExponent) {
      if (current === start) {
        this.ix("Unexpected symbol '+' in numeric literal");
      }
      isExponentPositive = true;
      current = current + 1 | 0;
      continue $l$loop_4;
    }
    if (ch === _Char___init__impl__6a9atx(45)) {
      if (!(current === start)) {
        this.ix("Unexpected symbol '-' in numeric literal");
      }
      isNegative = true;
      current = current + 1 | 0;
      continue $l$loop_4;
    }
    var token = charToTokenClass(ch);
    if (!(token === 0))
      break $l$loop_4;
    current = current + 1 | 0;
    var digit = Char__minus_impl_a2frrh(ch, _Char___init__impl__6a9atx(48));
    if (!(0 <= digit ? digit <= 9 : false)) {
      this.ix("Unexpected symbol '" + toString_1(ch) + "' in numeric literal");
    }
    if (hasExponent) {
      // Inline function 'kotlin.Long.times' call
      // Inline function 'kotlin.Long.plus' call
      exponentAccumulator = exponentAccumulator.m2(toLong(10)).k2(toLong(digit));
      continue $l$loop_4;
    }
    // Inline function 'kotlin.Long.times' call
    // Inline function 'kotlin.Long.minus' call
    accumulator = accumulator.m2(toLong(10)).l2(toLong(digit));
    if (accumulator.z(new Long(0, 0)) > 0) {
      this.ix('Numeric value overflow');
    }
  }
  var hasChars = !(current === start);
  if (start === current || (isNegative && start === (current - 1 | 0))) {
    this.ix('Expected numeric literal');
  }
  if (hasQuotation) {
    if (!hasChars) {
      this.ix('EOF');
    }
    if (!(charSequenceGet(this.p12(), current) === _Char___init__impl__6a9atx(34))) {
      this.ix('Expected closing quotation mark');
    }
    current = current + 1 | 0;
  }
  this.dv_1 = current;
  if (hasExponent) {
    var doubleAccumulator = accumulator.z2() * consumeNumericLiteral$calculateExponent(exponentAccumulator, isExponentPositive);
    if (doubleAccumulator > (new Long(-1, 2147483647)).z2() || doubleAccumulator < (new Long(0, -2147483648)).z2()) {
      this.ix('Numeric value overflow');
    }
    // Inline function 'kotlin.math.floor' call
    if (!(Math.floor(doubleAccumulator) === doubleAccumulator)) {
      this.ix("Can't convert " + doubleAccumulator + ' to Long');
    }
    accumulator = numberToLong(doubleAccumulator);
  }
  var tmp_0;
  if (isNegative) {
    tmp_0 = accumulator;
  } else if (!accumulator.equals(new Long(0, -2147483648))) {
    tmp_0 = accumulator.p2();
  } else {
    this.ix('Numeric value overflow');
  }
  return tmp_0;
};
protoOf(AbstractJsonLexer).d10 = function () {
  var current = this.s12();
  if (current === charSequenceLength(this.p12())) {
    this.ix('EOF');
  }
  var tmp;
  if (charSequenceGet(this.p12(), current) === _Char___init__impl__6a9atx(34)) {
    current = current + 1 | 0;
    tmp = true;
  } else {
    tmp = false;
  }
  var hasQuotation = tmp;
  var result = consumeBoolean2(this, current);
  if (hasQuotation) {
    if (this.dv_1 === charSequenceLength(this.p12())) {
      this.ix('EOF');
    }
    if (!(charSequenceGet(this.p12(), this.dv_1) === _Char___init__impl__6a9atx(34))) {
      this.ix('Expected closing quotation mark');
    }
    this.dv_1 = this.dv_1 + 1 | 0;
  }
  return result;
};
function charToTokenClass(c) {
  var tmp;
  // Inline function 'kotlin.code' call
  if (Char__toInt_impl_vasixd(c) < 126) {
    var tmp_0 = CharMappings_getInstance().a13_1;
    // Inline function 'kotlin.code' call
    tmp = tmp_0[Char__toInt_impl_vasixd(c)];
  } else {
    tmp = 0;
  }
  return tmp;
}
function tokenDescription(token) {
  return token === 1 ? "quotation mark '\"'" : token === 2 ? "string escape sequence '\\'" : token === 4 ? "comma ','" : token === 5 ? "colon ':'" : token === 6 ? "start of the object '{'" : token === 7 ? "end of the object '}'" : token === 8 ? "start of the array '['" : token === 9 ? "end of the array ']'" : token === 10 ? 'end of the input' : token === 127 ? 'invalid token' : 'valid token';
}
function escapeToChar(c) {
  return c < 117 ? CharMappings_getInstance().z12_1[c] : _Char___init__impl__6a9atx(0);
}
function initEscape($this) {
  var inductionVariable = 0;
  if (inductionVariable <= 31)
    do {
      var i = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      initC2ESC($this, i, _Char___init__impl__6a9atx(117));
    }
     while (inductionVariable <= 31);
  initC2ESC($this, 8, _Char___init__impl__6a9atx(98));
  initC2ESC($this, 9, _Char___init__impl__6a9atx(116));
  initC2ESC($this, 10, _Char___init__impl__6a9atx(110));
  initC2ESC($this, 12, _Char___init__impl__6a9atx(102));
  initC2ESC($this, 13, _Char___init__impl__6a9atx(114));
  initC2ESC_0($this, _Char___init__impl__6a9atx(47), _Char___init__impl__6a9atx(47));
  initC2ESC_0($this, _Char___init__impl__6a9atx(34), _Char___init__impl__6a9atx(34));
  initC2ESC_0($this, _Char___init__impl__6a9atx(92), _Char___init__impl__6a9atx(92));
}
function initCharToToken($this) {
  var inductionVariable = 0;
  if (inductionVariable <= 32)
    do {
      var i = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      initC2TC($this, i, 127);
    }
     while (inductionVariable <= 32);
  initC2TC($this, 9, 3);
  initC2TC($this, 10, 3);
  initC2TC($this, 13, 3);
  initC2TC($this, 32, 3);
  initC2TC_0($this, _Char___init__impl__6a9atx(44), 4);
  initC2TC_0($this, _Char___init__impl__6a9atx(58), 5);
  initC2TC_0($this, _Char___init__impl__6a9atx(123), 6);
  initC2TC_0($this, _Char___init__impl__6a9atx(125), 7);
  initC2TC_0($this, _Char___init__impl__6a9atx(91), 8);
  initC2TC_0($this, _Char___init__impl__6a9atx(93), 9);
  initC2TC_0($this, _Char___init__impl__6a9atx(34), 1);
  initC2TC_0($this, _Char___init__impl__6a9atx(92), 2);
}
function initC2ESC($this, c, esc) {
  if (!(esc === _Char___init__impl__6a9atx(117))) {
    // Inline function 'kotlin.code' call
    var tmp$ret$0 = Char__toInt_impl_vasixd(esc);
    $this.z12_1[tmp$ret$0] = numberToChar(c);
  }
}
function initC2ESC_0($this, c, esc) {
  // Inline function 'kotlin.code' call
  var tmp$ret$0 = Char__toInt_impl_vasixd(c);
  return initC2ESC($this, tmp$ret$0, esc);
}
function initC2TC($this, c, cl) {
  $this.a13_1[c] = cl;
}
function initC2TC_0($this, c, cl) {
  // Inline function 'kotlin.code' call
  var tmp$ret$0 = Char__toInt_impl_vasixd(c);
  return initC2TC($this, tmp$ret$0, cl);
}
function CharMappings() {
  CharMappings_instance = this;
  this.z12_1 = charArray(117);
  this.a13_1 = new Int8Array(126);
  initEscape(this);
  initCharToToken(this);
}
var CharMappings_instance;
function CharMappings_getInstance() {
  if (CharMappings_instance == null)
    new CharMappings();
  return CharMappings_instance;
}
function StringJsonLexerWithComments(source) {
  StringJsonLexer.call(this, source);
}
protoOf(StringJsonLexerWithComments).gy = function () {
  var source = this.p12();
  var cpos = this.s12();
  if (cpos >= source.length || cpos === -1)
    return 10;
  this.dv_1 = cpos + 1 | 0;
  return charToTokenClass(charSequenceGet(source, cpos));
};
protoOf(StringJsonLexerWithComments).cy = function () {
  var current = this.s12();
  if (current >= this.p12().length || current === -1)
    return false;
  return this.t12(charSequenceGet(this.p12(), current));
};
protoOf(StringJsonLexerWithComments).pz = function (expected) {
  var source = this.p12();
  var current = this.s12();
  if (current >= source.length || current === -1) {
    this.dv_1 = -1;
    this.v12(expected);
  }
  var c = charSequenceGet(source, current);
  this.dv_1 = current + 1 | 0;
  if (c === expected)
    return Unit_instance;
  else {
    this.v12(expected);
  }
};
protoOf(StringJsonLexerWithComments).by = function () {
  var source = this.p12();
  var cpos = this.s12();
  if (cpos >= source.length || cpos === -1)
    return 10;
  this.dv_1 = cpos;
  return charToTokenClass(charSequenceGet(source, cpos));
};
protoOf(StringJsonLexerWithComments).s12 = function () {
  var current = this.dv_1;
  if (current === -1)
    return current;
  var source = this.p12();
  $l$loop_1: while (current < source.length) {
    var c = charSequenceGet(source, current);
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.isWs' call
    if (c === _Char___init__impl__6a9atx(32) || c === _Char___init__impl__6a9atx(10) || c === _Char___init__impl__6a9atx(13) || c === _Char___init__impl__6a9atx(9)) {
      current = current + 1 | 0;
      continue $l$loop_1;
    }
    if (c === _Char___init__impl__6a9atx(47) && (current + 1 | 0) < source.length) {
      var tmp0_subject = charSequenceGet(source, current + 1 | 0);
      if (tmp0_subject === _Char___init__impl__6a9atx(47)) {
        current = indexOf_0(source, _Char___init__impl__6a9atx(10), current + 2 | 0);
        if (current === -1) {
          current = source.length;
        } else {
          current = current + 1 | 0;
        }
        continue $l$loop_1;
      } else if (tmp0_subject === _Char___init__impl__6a9atx(42)) {
        current = indexOf(source, '*/', current + 2 | 0);
        if (current === -1) {
          this.dv_1 = source.length;
          this.ix('Expected end of the block comment: "*/", but had EOF instead');
        } else {
          current = current + 2 | 0;
        }
        continue $l$loop_1;
      }
    }
    break $l$loop_1;
  }
  this.dv_1 = current;
  return current;
};
function StringJsonLexer(source) {
  AbstractJsonLexer.call(this);
  this.k13_1 = source;
}
protoOf(StringJsonLexer).p12 = function () {
  return this.k13_1;
};
protoOf(StringJsonLexer).q12 = function (position) {
  return position < this.p12().length ? position : -1;
};
protoOf(StringJsonLexer).gy = function () {
  var source = this.p12();
  var cpos = this.dv_1;
  $l$loop: while (!(cpos === -1) && cpos < source.length) {
    var _unary__edvuaz = cpos;
    cpos = _unary__edvuaz + 1 | 0;
    var c = charSequenceGet(source, _unary__edvuaz);
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.isWs' call
    if (c === _Char___init__impl__6a9atx(32) || c === _Char___init__impl__6a9atx(10) || c === _Char___init__impl__6a9atx(13) || c === _Char___init__impl__6a9atx(9))
      continue $l$loop;
    this.dv_1 = cpos;
    return charToTokenClass(c);
  }
  this.dv_1 = source.length;
  return 10;
};
protoOf(StringJsonLexer).cy = function () {
  var current = this.dv_1;
  if (current === -1)
    return false;
  var source = this.p12();
  $l$loop: while (current < source.length) {
    var c = charSequenceGet(source, current);
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.isWs' call
    if (c === _Char___init__impl__6a9atx(32) || c === _Char___init__impl__6a9atx(10) || c === _Char___init__impl__6a9atx(13) || c === _Char___init__impl__6a9atx(9)) {
      current = current + 1 | 0;
      continue $l$loop;
    }
    this.dv_1 = current;
    return this.t12(c);
  }
  this.dv_1 = current;
  return false;
};
protoOf(StringJsonLexer).s12 = function () {
  var current = this.dv_1;
  if (current === -1)
    return current;
  var source = this.p12();
  $l$loop: while (current < source.length) {
    var c = charSequenceGet(source, current);
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.isWs' call
    if (c === _Char___init__impl__6a9atx(32) || c === _Char___init__impl__6a9atx(10) || c === _Char___init__impl__6a9atx(13) || c === _Char___init__impl__6a9atx(9)) {
      current = current + 1 | 0;
    } else {
      break $l$loop;
    }
  }
  this.dv_1 = current;
  return current;
};
protoOf(StringJsonLexer).pz = function (expected) {
  if (this.dv_1 === -1) {
    this.v12(expected);
  }
  var source = this.p12();
  var cpos = this.dv_1;
  $l$loop: while (cpos < source.length) {
    var _unary__edvuaz = cpos;
    cpos = _unary__edvuaz + 1 | 0;
    var c = charSequenceGet(source, _unary__edvuaz);
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.isWs' call
    if (c === _Char___init__impl__6a9atx(32) || c === _Char___init__impl__6a9atx(10) || c === _Char___init__impl__6a9atx(13) || c === _Char___init__impl__6a9atx(9))
      continue $l$loop;
    this.dv_1 = cpos;
    if (c === expected)
      return Unit_instance;
    this.v12(expected);
  }
  this.dv_1 = -1;
  this.v12(expected);
};
protoOf(StringJsonLexer).vz = function () {
  this.pz(_Char___init__impl__6a9atx(34));
  var current = this.dv_1;
  var closingQuote = indexOf_0(this.p12(), _Char___init__impl__6a9atx(34), current);
  if (closingQuote === -1) {
    this.ey();
    this.w12(1, false);
  }
  var inductionVariable = current;
  if (inductionVariable < closingQuote)
    do {
      var i = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      if (charSequenceGet(this.p12(), i) === _Char___init__impl__6a9atx(92)) {
        return this.consumeString2(this.p12(), this.dv_1, i);
      }
    }
     while (inductionVariable < closingQuote);
  this.dv_1 = closingQuote + 1 | 0;
  // Inline function 'kotlin.text.substring' call
  // Inline function 'kotlin.js.asDynamic' call
  return this.p12().substring(current, closingQuote);
};
protoOf(StringJsonLexer).xz = function (keyToMatch, isLenient) {
  var positionSnapshot = this.dv_1;
  try {
    if (!(this.gy() === 6))
      return null;
    var firstKey = this.sz(isLenient);
    if (!(firstKey === keyToMatch))
      return null;
    this.x12();
    if (!(this.gy() === 5))
      return null;
    return this.sz(isLenient);
  }finally {
    this.dv_1 = positionSnapshot;
    this.x12();
  }
};
function StringJsonLexer_0(json, source) {
  return !json.qu_1.xv_1 ? new StringJsonLexer(source) : new StringJsonLexerWithComments(source);
}
function get_schemaCache(_this__u8e3s4) {
  return _this__u8e3s4.su_1;
}
function createMapForCache(initialCapacity) {
  return HashMap_init_$Create$(initialCapacity);
}
//region block: post-declaration
protoOf(defer$1).ri = get_isNullable;
protoOf(defer$1).si = get_isInline;
protoOf(defer$1).ui = get_annotations;
//endregion
//region block: init
Companion_instance = new Companion();
Companion_instance_0 = new Companion_0();
Companion_instance_1 = new Companion_1();
Companion_instance_2 = new Companion_2();
Tombstone_instance = new Tombstone();
//endregion
//region block: exports
export {
  Default_getInstance as Default_getInstance3bgzrb1w1dmdh,
  JsonArray as JsonArray2urf8ey7u44sd,
  JsonObjectBuilder as JsonObjectBuilder2nl6rv6vdayuk,
  JsonObject as JsonObjectee06ihoeeiqj,
  JsonPrimitive_0 as JsonPrimitiveolttw629wj53,
  JsonPrimitive_1 as JsonPrimitive1xkjzc5d7ihuv,
  JsonPrimitive as JsonPrimitive3ttzjh2ft5dnx,
  add as add2mhilexupr285,
  get_booleanOrNull as get_booleanOrNull376axlcpdhkmo,
  get_doubleOrNull as get_doubleOrNull2fo14gjg922um,
  get_intOrNull as get_intOrNulld29i64b3udf,
  get_jsonObject as get_jsonObject2u4z2ch1uuca9,
  putJsonArray as putJsonArray1vg6msz2wcer6,
  put_1 as puthzp5cbwyvxpw,
  put as put2xyujhcf0ewjd,
  put_0 as put3nck2c3wvxqib,
};
//endregion

//# sourceMappingURL=kotlinx-serialization-kotlinx-serialization-json.mjs.map
