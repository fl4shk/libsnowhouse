package libsnowhouse

import scala.collection.immutable
import scala.collection.mutable._
import spinal.core._
import spinal.core.formal._
import spinal.core.sim._
import spinal.lib._
import spinal.lib.misc.pipeline._

import libcheesevoyage.general._
import libcheesevoyage.math._
import libcheesevoyage.bus.lcvStall._
import libcheesevoyage.bus.lcvBus._

//case class SnowHouseForIpcBranchPredictorPayload(
//  cfg: SnowHouseConfig
//) extends Bundle {
//  //--------
//  require(
//    cfg.optForIpc
//  )
//  //--------
//  //val nextPc
//  //--------
//}

case class SnowHouseForIpcPayload(
  cfg: SnowHouseConfig,
) extends Bundle {
  //--------
  require(
    cfg.optForIpc
  )
  //--------
  val myRegPcVec = (
    Vec.fill(cfg.lowerMyFanoutRegPc)(
      UInt(cfg.mainAddrWidth bits)
    )
  )
  val regPcPlus1Instr = (
    UInt(
      //cfg.mainWidth bits
      cfg.mainAddrWidth bits
    )
  )
  val psIfRegPcSetItCnt = (
    UInt(cfg.myPsIfRegPcSetItCntWidth bits)
  )
  val regPcSetItCnt = (
    Vec.fill(cfg.lowerMyFanoutMain)(
      UInt(
        //cfg.instrCntWidth bits
        //2 bits
        cfg.regPcSetItCntWidth bits
      )
    )
  )
  val regPcPlusInstrSize = (
    UInt(
      //cfg.mainWidth bits
      cfg.mainAddrWidth bits
    )
  )
  val regPcPlusImm = (
    UInt(
      //cfg.mainWidth bits
      cfg.mainAddrWidth bits
    )
  )
  def myRegPcRange = (
    myRegPcVec.head.high downto log2Up(cfg.instrSizeBytes)
  )
  //--------
  val imm = (
    Vec.fill(cfg.lowerMyFanoutMain)(
      UInt(cfg.mainWidth bits)
    )
  )
  //--------
  val rdGprWord = (
    Vec.fill(cfg.regFileCfg.modRdPortCnt)(
      UInt(cfg.mainWidth bits)
    )
  )
  val wrGprWord = (
    Vec.fill(cfg.optMaxNumWrGprs)(
      UInt(cfg.mainWidth bits)
    )
  )

  val rdGprIdxVec = (
    Vec.fill(cfg.regFileCfg.modRdPortCnt)(
      UInt(log2Up(cfg.numGprs) bits)
    )
  )
  val rdRenamedGprIdxVec = (
    Vec.fill(cfg.regFileCfg.modRdPortCnt)(
      UInt(log2Up(cfg.numRenamedGprs) bits)
    )
  )

  val wrGprIdxVec = (
    Vec.fill(cfg.optMaxNumWrGprs)(
      UInt(log2Up(cfg.numGprs) bits)
    )
  )
  val wrRenamedGprIdxVec = (
    Vec.fill(cfg.optMaxNumWrGprs)(
      UInt(log2Up(cfg.numRenamedGprs) bits)
    )
  )
  //--------
  val rdGprFwdIdx = (
    Vec.fill(cfg.regFileCfg.modRdPortCnt)(
      UInt(log2Up(
        cfg.optForFmaxPsExFwdSize //+ 1
      ) bits)
    )
  )
  //--------
  //val splitOp = (
  //  SnowHouseSplitOp(cfg=cfg)
  //)
  val op = (
    // TODO: *MAYBE* support a new `splitOp`?
    UInt(log2Up(cfg.opInfoMap.size) bits)
  )
  //--------
  val encInstr = (
    Vec.fill(cfg.optMaxNumWrGprs)(
      UInt(cfg.instrMainWidth bits)
    )
  )
  //--------
  val bubble = Bool()
  //--------
}

case class SnowHouseForIpcSetPcPayload(
  cfg: SnowHouseConfig,
) extends Bundle {
  //--------
  require(
    cfg.optForIpc
  )
  //--------
  val srcRegPc = UInt(cfg.mainAddrWidth bits)
  val dstRegPc = UInt(cfg.mainAddrWidth bits)
  //--------
}

case class SnowHouseForIpcPipeStageInstrFetchIo(
  cfg: SnowHouseConfig,
) extends Bundle {
  //--------
  require(
    cfg.optForIpc
  )
  //--------
  val down = (
    master(Stream(
      SnowHouseForIpcPayload(cfg=cfg)
    ))
  )
  //--------
  val lcvIbus = (
    master(LcvBusIo(
      cfg=cfg.subCfg.lcvIbusEtcCfg.loBusCfg,
    ))
  )
  //--------
  val setPc = (
    slave(Flow(
      SnowHouseForIpcSetPcPayload(cfg=cfg)
    ))
  )
  //--------
}

case class SnowHouseForIpcPipeStageInstrFetch(
  cfg: SnowHouseConfig,
) extends Component {
  //--------
  require(
    cfg.optForIpc
  )
  //--------
  val io = SnowHouseForIpcPipeStageInstrFetchIo(cfg=cfg)
  //--------
  val myH2dPushStm = (
    cloneOf(io.lcvIbus.h2dBus)
  )
  myH2dPushStm.addr := (
    RegNext(
      myH2dPushStm.addr,
      init=myH2dPushStm.addr.getZero
    )
  )
  myH2dPushStm.byteSize := log2Up(cfg.instrMainWidth / 8)
  myH2dPushStm.isWrite := False
  myH2dPushStm.data := 0x0

  val nextSrc = cloneOf(myH2dPushStm.src)
  val rSrc = (
    RegNext(
      nextSrc.asSInt,
      //init=nextSrc.getZero,
    )
    init(-2)
  )
  val tempSrcRnw = (
    RegNextWhen(
      next=rSrc,
      cond=myH2dPushStm.fire,
    )
    init(-2)
  )
  nextSrc := rSrc.asUInt
  myH2dPushStm.src := rSrc.asUInt
  when (myH2dPushStm.fire) {
    nextSrc := rSrc.asUInt + 1
  } otherwise {
    myH2dPushStm.src := tempSrcRnw.asUInt
  }
  //--------
  val myReadyIshCond = Bool()
  val myReadyIshCondShared = (
    myH2dPushStm.fire
  )
  myReadyIshCond := (
    myReadyIshCondShared
  )
  //--------
  val myRegPcSetItCnt = (
    UInt(cfg.myPsIfRegPcSetItCntWidth bits)
  )
  val rPrevRegPcSetItCnt = {
    val temp = (
      RegNextWhen(
        next=myRegPcSetItCnt,
        cond=myReadyIshCond,
      )
      init(0x0)
    )
    temp
  }
  myRegPcSetItCnt.allowOverride
  myRegPcSetItCnt := rPrevRegPcSetItCnt

  case class MyIbusTempPayload(
    hasInstr: Boolean,
  ) extends Bundle {
    val instr = (
      hasInstr
    ) generate (
      UInt(cfg.instrMainWidth bits)
    )

    val psIfRegPcSetItCnt = (
      cloneOf(myRegPcSetItCnt)
    )

    val myIbusRegPcInfo = (
      MyIbusRegPcInfo(cfg=cfg)
    )
  }

  def myIbusTempRamDepth = (
    //1 << (cfg.subCfg.myLcvBusSrcWidth + 2)
    1 << cfg.subCfg.myLcvBusSrcWidth
    //128
    //8
  )
  //--------
  def myIbusTempRamSetWordFunc(
    outp: MyIbusTempPayload,
    inp: MyIbusTempPayload,
    word: MyIbusTempPayload,
  ): Unit = {
    outp.psIfRegPcSetItCnt := word.psIfRegPcSetItCnt
    outp.myIbusRegPcInfo := word.myIbusRegPcInfo
    outp.instr.allowOverride
    outp.instr := inp.instr
  }

  val myIbusTempRamEtc = {
    val depth = myIbusTempRamDepth
    StreamFifo(
      dataType=MyIbusTempPayload(hasInstr=false),
      depth=depth,
      latency=(
        //2
        0
        //1
      ),
      forFMax=true,
    )
  }

  val rIbusTempRamInitCnt = {
    val temp = Reg(UInt((cfg.subCfg.myLcvBusSrcWidth + 2) bits))
    temp.init(temp.getZero)
    temp
  }

  // NOTE:
  // setting `myH2dPushStm.valid` to a constant `True` can cause issues
  // if the `libsnowhouse` implementation of a CPU is hooked up a
  // non-pipelined `LcvBus` instruction source
  // (such as FL4SHK's own `LcvBusMemSlowUnlessBurst` module)
  myH2dPushStm.valid := False
  val rSeenFirstBusH2dFire = Reg(Bool(), init=False)
  when (
    RegNext(
      True,
      init=False
    )
  ) {
    myH2dPushStm.valid := True
  }

  val myIbusRegPcInfo = MyIbusRegPcInfo(cfg=cfg)
  //val myD2hPopStm = lcvIbus.d2hBus
  val myIbusTempFifo = (
    StreamFifo(
      dataType=cloneOf(io.lcvIbus.d2hBus.payload),
      depth=myIbusTempRamDepth,
      latency=(
        //2
        0
        //1
      ),
      forFMax=true,
    )
  )
  def myD2hPopStm = myIbusTempFifo.io.pop
  myIbusTempFifo.io.push << io.lcvIbus.d2hBus

  val myIbusTempFork = StreamFork(
    input=myH2dPushStm,
    portCount=2,
    synchronous=true,
  )

  val myIbusTempJoin = StreamJoin(
    myD2hPopStm,
    myIbusTempRamEtc.io.pop
  )
  myIbusTempJoin.translateInto(
    io.down
  )(
    dataAssignment=(outp, inp) => {
    }
  )

  myIbusTempFork.head.translateInto(
    myIbusTempRamEtc.io.push
  )(
    dataAssignment=(outp, inp) => {
      outp.psIfRegPcSetItCnt := (
        myRegPcSetItCnt
      )
      outp.myIbusRegPcInfo := (
        myIbusRegPcInfo
      )
    }
  )
  //--------
  io.lcvIbus.h2dBus << myIbusTempFork.last
  //--------
}
